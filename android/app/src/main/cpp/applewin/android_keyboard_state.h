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
// The RESET key: alone it does nothing; with CTRL it is a Ctrl-Reset.
constexpr int kAndroidKeyReset = 0x104;
constexpr int kAndroidKeyCtrlReset = 0x105;

class AndroidKeyboardState {
public:
    /**
     * Debug trace: every change to the latch, so a lost key can be followed
     * (who read it, who cleared it). Off unless set; one line per change, not
     * per read, so a program polling the keyboard doesn't flood the log.
     */
    enum class TraceEvent {
        Latched,        // key goes in the latch (typed or pasted)
        Replaced,       // a key already read is replaced by a new one
        Read,           // the program reads a waiting key ($C000) for the first time
        Cleared,        // the program clears the strobe: the key is taken
        KeptFromFlush,  // a clear before the pasted key was read: kept (not stray)
        SeenEmpty,      // after a pasted key was taken, the program saw no new key yet
        PasteStart,
        PasteCancel
    };
    /** [key]: the key concerned; [pasteLeft]: characters still to paste. */
    using Trace = void (*)(TraceEvent event, uint8_t key, size_t pasteLeft);
    void setTrace(Trace trace) { trace_ = trace; }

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
    // so nothing is overwritten however slowly the program reads, and then
    // only once the program has read $C000 again and seen no new key, as it
    // would with a person typing. (Zork's interpreter takes a key with the
    // ROM's RDKEY, then reads $C000 again for it: a next key already there
    // would replace it.) After a RETURN there is a short pause instead (see
    // pasteReturnGapCycles) so the line can be processed first. Typed keys
    // are ignored while a paste runs.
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
    /** A pasted key was taken; the next waits until $C000 is read once with none. */
    bool pasteAwaitEmptyRead_ = false;
    /** A pasted RETURN was taken; waiting for the gap before the next one. */
    bool pasteHold_ = false;
    uint64_t pasteHoldUntil_ = 0;

    void trace(TraceEvent event, uint8_t key) const
    {
        if (trace_)
            trace_(event, key, paste_.size());
    }

    Trace trace_ = nullptr;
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

