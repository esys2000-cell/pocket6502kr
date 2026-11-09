#include "android_keyboard_state.h"

#include <cstdlib>
#include <iostream>
#include <string>

namespace
{
void expect(bool condition, const std::string &message)
{
    if (!condition)
    {
        std::cerr << "FAIL: " << message << '\n';
        std::exit(1);
    }
}

void testLatchStrobeAndKeyUp()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 'A', true, 0);
    expect(keyboard.readData() == 0xc1, "keydown sets latch and strobe");
    keyboard.keyUp(1, true, 0);
    expect(keyboard.readData() == 0xc1, "keyup does not clear strobe");
    expect(keyboard.clearStrobe() == 0xc1, "clear returns latched key");
    expect(keyboard.readData() == 0x41, "cleared latch retains character");
}

void testIIeAkdTracksPhysicalIdentities()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(10, 'A', true, 0);
    keyboard.keyDown(11, 'A', true, 0);
    expect(keyboard.readFlag() == 0xc1, "AKD is set with duplicate keys held");
    keyboard.keyUp(10, true, 0);
    expect(keyboard.readFlag() == 0xc1, "one duplicate release retains AKD");
    keyboard.keyUp(11, true, 0);
    expect(keyboard.readFlag() == 0x41, "last release clears AKD");
}

void testIIeAutomaticRepeatTiming()
{
    AndroidKeyboardState keyboard;
    const uint64_t start = 1234;
    keyboard.keyDown(1, 'X', true, start);
    keyboard.clearStrobe();
    keyboard.update(
        start + AndroidKeyboardState::initialRepeatCycles() - 1,
        true);
    expect(!keyboard.keyWaiting(), "IIe does not repeat before delay");
    keyboard.update(
        start + AndroidKeyboardState::initialRepeatCycles(),
        true);
    expect(keyboard.readData() == 0xd8, "IIe repeats at initial deadline");
    keyboard.clearStrobe();
    keyboard.update(
        start +
            AndroidKeyboardState::initialRepeatCycles() +
            AndroidKeyboardState::repeatIntervalCycles(),
        true);
    expect(keyboard.keyWaiting(), "IIe repeats at configured interval");
}

void testIIeRepeatsMostRecentHeldKey()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 'A', true, 0);
    keyboard.keyDown(2, 'B', true, 10);
    keyboard.clearStrobe();
    keyboard.clearStrobe();
    keyboard.update(
        10 + AndroidKeyboardState::initialRepeatCycles(),
        true);
    expect(keyboard.readData() == 0xc2, "most recent held key repeats");
    keyboard.clearStrobe();

    const uint64_t releaseCycle =
        10 + AndroidKeyboardState::initialRepeatCycles();
    keyboard.keyUp(2, true, releaseCycle);
    keyboard.update(
        releaseCycle + AndroidKeyboardState::initialRepeatCycles(),
        true);
    expect(keyboard.readData() == 0xc1, "repeat falls back to prior held key");
}

void testAppleIINeedsRept()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 'R', false, 0);
    keyboard.clearStrobe();
    keyboard.update(AndroidKeyboardState::initialRepeatCycles() * 2, false);
    expect(!keyboard.keyWaiting(), "Apple II does not automatically repeat");

    keyboard.keyDown(2, kAndroidKeyRept, false, 100);
    expect(keyboard.readData() == 0xd2, "REPT immediately duplicates held key");
    keyboard.clearStrobe();
    keyboard.update(
        100 + AndroidKeyboardState::repeatIntervalCycles(),
        false);
    expect(keyboard.keyWaiting(), "REPT repeats while character remains held");
    keyboard.clearStrobe();
    keyboard.keyUp(2, false, 200);
    keyboard.update(
        200 + AndroidKeyboardState::repeatIntervalCycles() * 2,
        false);
    expect(!keyboard.keyWaiting(), "releasing REPT stops Apple II repeat");
}

void testReptAloneDuplicatesLastCharacterOnce()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 'Q', false, 0);
    keyboard.keyUp(1, false, 0);
    keyboard.clearStrobe();
    keyboard.keyDown(2, kAndroidKeyRept, false, 10);
    expect(keyboard.readData() == 0xd1, "REPT recalls last character");
    keyboard.clearStrobe();
    keyboard.update(
        10 + AndroidKeyboardState::repeatIntervalCycles() * 2,
        false);
    expect(!keyboard.keyWaiting(), "REPT alone only fires once");
}

void testIIeIgnoresRept()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 'E', true, 0);
    keyboard.clearStrobe();
    keyboard.keyDown(2, kAndroidKeyRept, true, 1);
    expect(!keyboard.keyWaiting(), "IIe ignores the legacy REPT key");
}

void testReleaseAllAndReset()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 'P', true, 0);
    keyboard.clearStrobe();
    keyboard.releaseAll();
    expect(!keyboard.anyCharacterKeyHeld(), "release-all clears AKD");
    keyboard.update(AndroidKeyboardState::initialRepeatCycles(), true);
    expect(!keyboard.keyWaiting(), "release-all cancels repeat");
    expect(keyboard.readData() == 0x50, "release-all retains latch");

    keyboard.reset();
    expect(keyboard.readData() == 0, "reset clears latch");
}

void testNulAndSnapshotState()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 0, true, 0);
    expect(keyboard.anyCharacterKeyHeld(), "control-NUL participates in AKD");
    expect(keyboard.readData() == 0x80, "control-NUL sets strobe");

    keyboard.loadSnapshot('S', true);
    expect(!keyboard.anyCharacterKeyHeld(), "snapshot load clears physical keys");
    expect(keyboard.readData() == 0xd3, "snapshot restores waiting key");
}

void testMomentaryModifierState()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, kAndroidKeyLeftShift, true, 0);
    keyboard.keyDown(2, kAndroidKeyCtrl, true, 0);
    expect(keyboard.shiftHeld(), "left shift should be held");
    expect(keyboard.ctrlHeld(), "control should be held");
    expect(!keyboard.anyCharacterKeyHeld(), "modifiers must not set AKD");

    keyboard.keyDown(3, kAndroidKeyRightShift, true, 0);
    keyboard.keyUp(1, true, 1);
    expect(keyboard.shiftHeld(), "right shift should keep shift active");
    keyboard.keyUp(3, true, 1);
    keyboard.keyUp(2, true, 1);
    expect(!keyboard.shiftHeld(), "shift should clear after both shifts lift");
    expect(!keyboard.ctrlHeld(), "control should clear on key-up");

    keyboard.keyDown(4, kAndroidKeyCtrl, true, 2);
    keyboard.releaseAll();
    expect(!keyboard.ctrlHeld(), "release-all should clear modifiers");
}

void startPaste(AndroidKeyboardState &keyboard, const std::string &text)
{
    keyboard.startPaste(
        reinterpret_cast<const uint8_t *>(text.data()), text.size());
}

/**
 * Reads the next key like KEYIN does: poll $C000 until a key is there, then
 * clear $C010. (The first poll after a pasted key may see none yet.)
 */
uint8_t typeNext(AndroidKeyboardState &keyboard)
{
    uint8_t key = keyboard.readData();
    for (int polls = 0; !(key & 0x80) && polls < 3; polls++)
        key = keyboard.readData();
    keyboard.clearStrobe();
    return key;
}

void testPasteTypesOneCharacterAtATime()
{
    AndroidKeyboardState keyboard;
    startPaste(keyboard, "AB");
    expect(keyboard.pasteActive(), "paste should be active");
    expect(keyboard.pasteRemaining() == 2, "nothing taken yet");
    expect(keyboard.readData() == 0xc1, "first pasted character is latched");
    expect(keyboard.readData() == 0xc1, "polling again sees the same key");
    keyboard.clearStrobe();
    expect(keyboard.pasteRemaining() == 1, "A was taken");
    expect(keyboard.readData() == 0x41, "the next look sees A, taken, and no new key");
    expect(keyboard.readData() == 0xc2, "B follows on the look after");
    keyboard.clearStrobe();
    expect(!keyboard.pasteActive(), "paste ends after the last key");
    expect(keyboard.readData() == 0x42, "no strobe after the paste");
}

void testPasteSurvivesFlushWithoutRead()
{
    AndroidKeyboardState keyboard;
    startPaste(keyboard, "XY");
    keyboard.clearStrobe();
    keyboard.clearStrobe();
    expect(keyboard.pasteRemaining() == 2, "unread pasted key is kept");
    expect(typeNext(keyboard) == 0xd8, "X still arrives");
    expect(typeNext(keyboard) == 0xd9, "then Y");
}

void testPastePausesAfterReturn()
{
    AndroidKeyboardState keyboard;
    startPaste(keyboard, "A\rB");
    expect(typeNext(keyboard) == 0xc1, "A");
    expect(typeNext(keyboard) == 0x8d, "RETURN");
    expect(keyboard.readData() == 0x0d, "nothing latched right after RETURN");
    keyboard.update(1000, true);
    expect(keyboard.readData() == 0x0d, "still waiting during the gap");
    keyboard.update(
        1000 + AndroidKeyboardState::pasteReturnGapCycles() - 1, true);
    expect(keyboard.readData() == 0x0d, "gap not over yet");
    keyboard.update(
        1000 + AndroidKeyboardState::pasteReturnGapCycles(), true);
    expect(typeNext(keyboard) == 0xc2, "B arrives after the gap");
    expect(!keyboard.pasteActive(), "paste finished");
}

void testPasteIgnoresTypingAndCancels()
{
    AndroidKeyboardState keyboard;
    startPaste(keyboard, "AB");
    keyboard.keyDown(1, 'Z', true, 0);
    expect(typeNext(keyboard) == 0xc1, "typed Z is ignored during paste");
    keyboard.cancelPaste();
    expect(!keyboard.pasteActive(), "cancel stops the paste");
    expect(keyboard.readData() == 0x41, "B never came: nothing after A");
    keyboard.keyDown(2, 'Z', true, 0);
    expect(keyboard.readData() == 0xda, "typing works again after cancel");
}

// Zork's interpreter (enhanced IIe): RDKEY takes the key (poll $C000, clear
// $C010), then it reads $C000 again for the key. Used to get the NEXT pasted
// key there, so "LOOK" arrived as "OOK".
void testPasteSurvivesARereadAfterTheKeyIsTaken()
{
    AndroidKeyboardState keyboard;
    startPaste(keyboard, "LOOK\r");
    std::string got;
    for (int i = 0; i < 5; i++)
    {
        typeNext(keyboard);                                  // RDKEY
        got += static_cast<char>(keyboard.readData() & 0x7f); // LDA $C000; AND #$7F
    }
    expect(got == "LOOK\r", "every key read again is the key just taken");
}

void testPasteWaitsBehindTypedKeyAndResetClears()
{
    AndroidKeyboardState keyboard;
    keyboard.keyDown(1, 'Q', true, 0);
    keyboard.keyUp(1, true, 0);
    startPaste(keyboard, "A");
    expect(typeNext(keyboard) == 0xd1, "pending typed key comes first");
    expect(typeNext(keyboard) == 0xc1, "then the paste starts");

    startPaste(keyboard, "LONG");
    keyboard.reset();
    expect(!keyboard.pasteActive(), "reset cancels the paste");
}
} // namespace

int main()
{
    testLatchStrobeAndKeyUp();
    testIIeAkdTracksPhysicalIdentities();
    testIIeAutomaticRepeatTiming();
    testIIeRepeatsMostRecentHeldKey();
    testAppleIINeedsRept();
    testReptAloneDuplicatesLastCharacterOnce();
    testIIeIgnoresRept();
    testReleaseAllAndReset();
    testNulAndSnapshotState();
    testMomentaryModifierState();
    testPasteTypesOneCharacterAtATime();
    testPasteSurvivesFlushWithoutRead();
    testPastePausesAfterReturn();
    testPasteIgnoresTypingAndCancels();
    testPasteWaitsBehindTypedKeyAndResetClears();
    testPasteSurvivesARereadAfterTheKeyIsTaken();
    std::cout << "Android keyboard state tests passed\n";
    return 0;
}

