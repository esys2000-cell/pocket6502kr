#include "android_keyboard.h"

#include "CPU.h"
#include "Core.h"
#include "Keyboard.h"
#include "YamlHelper.h"

#ifndef NDEBUG
#include <android/log.h>
#endif

namespace
{
AndroidKeyboardState gKeyboard;
bool gCapsLock = true;

#ifndef NDEBUG
// Debug builds: every change to the keyboard latch, to logcat tag
// Pocket6502Keys (tools: keys-log.bat). PC is the 6502 code that touched the
// keyboard (just past the instruction); cycles time it.
void traceKey(AndroidKeyboardState::TraceEvent event, uint8_t key, size_t pasteLeft)
{
    static const char *const kNames[] = {
        "latched", "replaced", "read", "cleared", "kept-from-flush", "seen-empty", "paste-start",
        "paste-cancel"};
    const char c = (key >= 0x20 && key < 0x7f) ? static_cast<char>(key) : '.';
    __android_log_print(ANDROID_LOG_DEBUG, "Pocket6502Keys",
        "%-15s key=%02X '%c' pc=%04X cycles=%llu pasteLeft=%zu",
        kNames[static_cast<int>(event)], key, c, regs.pc,
        static_cast<unsigned long long>(g_nCumulativeCycles), pasteLeft);
}

[[maybe_unused]] const bool kTraceInstalled = (gKeyboard.setTrace(traceKey), true);
#endif

bool isIIeKeyboard()
{
    return IsAppleIIeOrAbove(GetApple2Type());
}
} // namespace

void AndroidKeyDown(int64_t pressToken, int logicalKey)
{
    gKeyboard.keyDown(
        pressToken,
        logicalKey,
        isIIeKeyboard(),
        g_nCumulativeCycles);
}

void AndroidKeyUp(int64_t pressToken)
{
    gKeyboard.keyUp(
        pressToken,
        isIIeKeyboard(),
        g_nCumulativeCycles);
}

void AndroidReleaseAllKeys()
{
    gKeyboard.releaseAll();
}

void AndroidKeyboardUpdate(uint64_t cumulativeCycles)
{
    gKeyboard.update(cumulativeCycles, isIIeKeyboard());
}

void AndroidSetCapsLock(bool enabled)
{
    gCapsLock = enabled;
}

void AndroidPasteStart(const uint8_t *text, size_t length)
{
    gKeyboard.startPaste(text, length);
}

void AndroidPasteCancel()
{
    gKeyboard.cancelPaste();
}

int AndroidPasteRemaining()
{
    if (!gKeyboard.pasteActive())
        return -1;
    return static_cast<int>(gKeyboard.pasteRemaining());
}

void addKeyToBuffer(BYTE key)
{
    gKeyboard.addCharacter(key);
}

void addTextToBuffer(const char *text)
{
    while (*text)
    {
        if (*text == '\n')
            gKeyboard.addCharacter(0x0d);
        else if (*text >= 0x20 && *text <= 0x7e)
            gKeyboard.addCharacter(static_cast<BYTE>(*text));
        ++text;
    }
}

bool KeybGetCapsStatus()
{
    return gCapsLock;
}

BYTE KeybGetKeycode()
{
    return gKeyboard.keycode();
}

BYTE KeybReadData()
{
    LogFileTimeUntilFirstKeyRead();
    return gKeyboard.readData();
}

BYTE KeybReadFlag()
{
    _ASSERT(!IS_APPLE2);
    return gKeyboard.readFlag();
}

BYTE KeybClearStrobe()
{
    return gKeyboard.clearStrobe();
}

void KeybReset()
{
    gKeyboard.reset();
}

bool KeybGetShiftStatus()
{
    return gKeyboard.shiftHeld();
}

bool KeybGetAltStatus()
{
    return false;
}

bool KeybGetCtrlStatus()
{
    return gKeyboard.ctrlHeld();
}

void KeybSetAltGrSendsWM_CHAR(bool)
{
}

void KeybSetCapsLock(bool state)
{
    AndroidSetCapsLock(state);
}

#define SS_YAML_KEY_LASTKEY "Last Key"
#define SS_YAML_KEY_KEYWAITING "Key Waiting"

static std::string KeybGetSnapshotStructName()
{
    static const std::string name("Keyboard");
    return name;
}

void KeybSaveSnapshot(YamlSaveHelper &yamlSaveHelper)
{
    YamlSaveHelper::Label state(
        yamlSaveHelper,
        "%s:\n",
        KeybGetSnapshotStructName().c_str());
    yamlSaveHelper.SaveHexUint8(
        SS_YAML_KEY_LASTKEY,
        gKeyboard.snapshotKey());
    yamlSaveHelper.SaveBool(
        SS_YAML_KEY_KEYWAITING,
        gKeyboard.keyWaiting());
}

void KeybLoadSnapshot(YamlLoadHelper &yamlLoadHelper, UINT version)
{
    if (!yamlLoadHelper.GetSubMap(KeybGetSnapshotStructName()))
        return;

    const BYTE key = static_cast<BYTE>(
        yamlLoadHelper.LoadUint(SS_YAML_KEY_LASTKEY));
    const bool keyWaiting =
        version >= 2 &&
        yamlLoadHelper.LoadBool(SS_YAML_KEY_KEYWAITING);
    gKeyboard.loadSnapshot(key, keyWaiting);
    yamlLoadHelper.PopMap();
}

