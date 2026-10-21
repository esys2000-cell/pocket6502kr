#pragma once

#include <cstddef>
#include <cstdint>
#include <deque>
#include <queue>
#include <unordered_map>

constexpr int kAndroidKeyRept = 0x100;
constexpr int kAndroidKeyLeftShift = 0x101;
constexpr int kAndroidKeyRightShift = 0x102;
constexpr int kAndroidKeyCtrl = 0x103;

class AndroidKeyboardState {
public:
    void keyDown(
        int64_t pressToken,
        int logicalKey,
        bool iieKeyboard,
        uint64_t cumulativeCycles);
    void keyUp(
        int64_t pressToken,
        bool iieKeyboard,
        uint64_t cumulativeCycles);
    void releaseAll();
    void update(
        uint64_t cumulativeCycles,
        bool iieKeyboard);

    void addCharacter(uint8_t key);
    uint8_t readData();
    uint8_t readFlag();
    uint8_t clearStrobe();
    void reset();

    bool anyCharacterKeyHeld() const;
    bool shiftHeld() const;
    bool ctrlHeld() const;
    uint8_t keycode() const;
    uint8_t snapshotKey() const;
    bool keyWaiting() const;
    void loadSnapshot(uint8_t key, bool keyWaiting);

    // Clipboard paste. Characters are typed one at a time: the next one is
    // latched only after the program has read and cleared the previous one,
    // so nothing is overwritten however slowly the program reads. After a
    // RETURN there is a short pause (see pasteReturnGapCycles) so the line
    // can be processed first. Typed keys are ignored while a paste runs.
    void startPaste(const uint8_t *text, size_t length);
    void cancelPaste();
    bool pasteActive() const;
    /** Characters not yet taken by the program, including one latched now. */
    size_t pasteRemaining() const;

    static uint64_t initialRepeatCycles();
    static uint64_t repeatIntervalCycles();
    static uint64_t pasteReturnGapCycles();

private:
    struct HeldKey {
        int logicalKey = 0;
        uint64_t pressOrder = 0;
    };

    static bool isCharacterKey(int logicalKey);
    bool isReptHeld() const;
    int64_t latestHeldCharacterToken() const;
    void stopRepeat();
    void scheduleRepeat(
        int64_t token,
        uint64_t delayCycles,
        uint64_t cumulativeCycles);
    void refreshRepeatCandidate(
        bool iieKeyboard,
        uint64_t cumulativeCycles);
    void feedPaste();

    std::deque<uint8_t> paste_;
    /** The key in the latch is a pasted character. */
    bool pasteLatched_ = false;
    /** A pasted RETURN was taken; waiting for the gap before the next one. */
    bool pasteHold_ = false;
    uint64_t pasteHoldUntil_ = 0;

    std::queue<uint8_t> keys_;
    uint8_t keycode_ = 0;
    uint8_t lastCharacter_ = 0;
    bool lastCharacterValid_ = false;
    bool keyWasRead_ = false;
    std::unordered_map<int64_t, HeldKey> heldKeys_;
    uint64_t nextPressOrder_ = 1;
    int64_t repeatingToken_ = 0;
    uint64_t nextRepeatCycle_ = 0;
};

