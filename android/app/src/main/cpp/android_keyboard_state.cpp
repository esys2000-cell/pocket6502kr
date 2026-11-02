#include "android_keyboard_state.h"

#include <algorithm>

namespace
{
constexpr uint64_t kCyclesPerSecond = 1022727;
constexpr size_t kMaxCatchUpRepeats = 8;
} // namespace

uint64_t AndroidKeyboardState::initialRepeatCycles()
{
    return kCyclesPerSecond / 2;
}

uint64_t AndroidKeyboardState::repeatIntervalCycles()
{
    return kCyclesPerSecond / 10;
}

uint64_t AndroidKeyboardState::pasteReturnGapCycles()
{
    // ~20 ms of Apple time: room for BASIC or an editor to store the line.
    return kCyclesPerSecond / 50;
}

bool AndroidKeyboardState::isCharacterKey(int logicalKey)
{
    return logicalKey >= 0 && logicalKey <= 0x7f;
}

bool AndroidKeyboardState::isReptHeld() const
{
    return std::any_of(
        heldKeys_.begin(),
        heldKeys_.end(),
        [](const auto &entry) {
            return entry.second.logicalKey == kAndroidKeyRept;
        });
}

int64_t AndroidKeyboardState::latestHeldCharacterToken() const
{
    int64_t token = 0;
    uint64_t order = 0;
    for (const auto &entry : heldKeys_)
    {
        if (isCharacterKey(entry.second.logicalKey) &&
            entry.second.pressOrder > order)
        {
            token = entry.first;
            order = entry.second.pressOrder;
        }
    }
    return token;
}

void AndroidKeyboardState::stopRepeat()
{
    repeatingToken_ = 0;
    nextRepeatCycle_ = 0;
}

void AndroidKeyboardState::scheduleRepeat(
    int64_t token,
    uint64_t delayCycles,
    uint64_t cumulativeCycles)
{
    repeatingToken_ = token;
    nextRepeatCycle_ = cumulativeCycles + delayCycles;
}

void AndroidKeyboardState::refreshRepeatCandidate(
    bool iieKeyboard,
    uint64_t cumulativeCycles)
{
    const int64_t token = latestHeldCharacterToken();
    if (!token)
    {
        stopRepeat();
        return;
    }

    if (iieKeyboard)
    {
        scheduleRepeat(token, initialRepeatCycles(), cumulativeCycles);
    }
    else if (isReptHeld())
    {
        scheduleRepeat(token, repeatIntervalCycles(), cumulativeCycles);
    }
    else
    {
        stopRepeat();
    }
}

void AndroidKeyboardState::addCharacter(uint8_t key)
{
    if (keyWasRead_ && !keys_.empty())
    {
        trace(TraceEvent::Replaced, keys_.front());
        keys_.pop();
        keyWasRead_ = false;
    }
    keys_.push(key);
    trace(TraceEvent::Latched, key);
    lastCharacter_ = key;
    lastCharacterValid_ = true;
}

void AndroidKeyboardState::keyDown(
    int64_t pressToken,
    int logicalKey,
    bool iieKeyboard,
    uint64_t cumulativeCycles)
{
    if (!pressToken || heldKeys_.find(pressToken) != heldKeys_.end())
        return;
    // Typing while a paste runs would mix into the pasted text.
    if (pasteActive())
        return;

    heldKeys_.emplace(
        pressToken,
        HeldKey{logicalKey, nextPressOrder_++});

    if (logicalKey == kAndroidKeyRept)
    {
        if (iieKeyboard)
            return;

        const int64_t characterToken = latestHeldCharacterToken();
        if (characterToken)
        {
            addCharacter(
                static_cast<uint8_t>(
                    heldKeys_.at(characterToken).logicalKey));
            scheduleRepeat(
                characterToken,
                repeatIntervalCycles(),
                cumulativeCycles);
        }
        else if (lastCharacterValid_)
        {
            addCharacter(lastCharacter_);
        }
        return;
    }

    if (!isCharacterKey(logicalKey))
        return;

    addCharacter(static_cast<uint8_t>(logicalKey));
    if (iieKeyboard)
    {
        scheduleRepeat(
            pressToken,
            initialRepeatCycles(),
            cumulativeCycles);
    }
    else if (isReptHeld())
    {
        scheduleRepeat(
            pressToken,
            repeatIntervalCycles(),
            cumulativeCycles);
    }
}

void AndroidKeyboardState::keyUp(
    int64_t pressToken,
    bool iieKeyboard,
    uint64_t cumulativeCycles)
{
    const auto held = heldKeys_.find(pressToken);
    if (held == heldKeys_.end())
        return;

    const bool wasRepeating = repeatingToken_ == pressToken;
    const bool wasRept = held->second.logicalKey == kAndroidKeyRept;
    heldKeys_.erase(held);

    if (wasRepeating || wasRept)
        refreshRepeatCandidate(iieKeyboard, cumulativeCycles);
}

void AndroidKeyboardState::releaseAll()
{
    heldKeys_.clear();
    nextPressOrder_ = 1;
    stopRepeat();
}

void AndroidKeyboardState::update(
    uint64_t cumulativeCycles,
    bool iieKeyboard)
{
    if (pasteHold_)
    {
        if (!pasteHoldUntil_)
        {
            pasteHoldUntil_ = cumulativeCycles + pasteReturnGapCycles();
        }
        else if (cumulativeCycles >= pasteHoldUntil_)
        {
            pasteHold_ = false;
            pasteHoldUntil_ = 0;
            feedPaste();
        }
    }

    if (!repeatingToken_ || !nextRepeatCycle_ ||
        cumulativeCycles < nextRepeatCycle_)
    {
        return;
    }

    const auto held = heldKeys_.find(repeatingToken_);
    if (held == heldKeys_.end() ||
        !isCharacterKey(held->second.logicalKey))
    {
        refreshRepeatCandidate(iieKeyboard, cumulativeCycles);
        return;
    }

    if (!iieKeyboard && !isReptHeld())
    {
        stopRepeat();
        return;
    }

    size_t repeats = 0;
    while (cumulativeCycles >= nextRepeatCycle_ &&
           repeats++ < kMaxCatchUpRepeats)
    {
        addCharacter(static_cast<uint8_t>(held->second.logicalKey));
        nextRepeatCycle_ += repeatIntervalCycles();
    }

    if (cumulativeCycles >= nextRepeatCycle_)
    {
        nextRepeatCycle_ =
            cumulativeCycles + repeatIntervalCycles();
    }
}

uint8_t AndroidKeyboardState::readData()
{
    if (!keys_.empty())
    {
        keycode_ = keys_.front();
        if (!keyWasRead_)
            trace(TraceEvent::Read, keycode_);
        keyWasRead_ = true;
        return keycode_ | 0x80;
    }
    if (pasteAwaitEmptyRead_)
    {
        // This read sees the key just taken, without its strobe, as on a real
        // Apple; the next pasted key comes for the reads after it.
        pasteAwaitEmptyRead_ = false;
        trace(TraceEvent::SeenEmpty, keycode_);
        const uint8_t seen = keycode_;
        feedPaste();
        return seen;
    }
    return keycode_;
}

uint8_t AndroidKeyboardState::readFlag()
{
    clearStrobe();
    return keycode_ | (anyCharacterKeyHeld() ? 0x80 : 0);
}

uint8_t AndroidKeyboardState::clearStrobe()
{
    if (keys_.empty())
        return 0;

    // A program clearing the strobe without having read the key is flushing
    // stray keypresses. A pasted character was never "stray", so keep it.
    if (pasteLatched_ && !keyWasRead_)
    {
        trace(TraceEvent::KeptFromFlush, keys_.front());
        return keys_.front() | 0x80;
    }

    keycode_ = keys_.front();
    keys_.pop();
    keyWasRead_ = false;
    trace(TraceEvent::Cleared, keycode_);

    if (pasteLatched_)
    {
        pasteLatched_ = false;
        if (keycode_ == 0x0d)
        {
            // Timed from the next update(), which runs once per video frame.
            pasteHold_ = true;
            pasteHoldUntil_ = 0;
            return keycode_ | 0x80;
        }
        if (!paste_.empty())
        {
            pasteAwaitEmptyRead_ = true;
            return keycode_ | 0x80;
        }
    }
    // Also starts a paste that was waiting behind a typed key.
    feedPaste();
    return keycode_ | 0x80;
}

void AndroidKeyboardState::feedPaste()
{
    if (paste_.empty() || pasteHold_ || pasteAwaitEmptyRead_ || !keys_.empty())
        return;
    addCharacter(paste_.front());
    paste_.pop_front();
    pasteLatched_ = true;
}

void AndroidKeyboardState::startPaste(const uint8_t *text, size_t length)
{
    cancelPaste();
    releaseAll();
    paste_.assign(text, text + length);
    trace(TraceEvent::PasteStart, keys_.empty() ? 0 : keys_.front());
    feedPaste();
}

void AndroidKeyboardState::cancelPaste()
{
    if (pasteActive())
        trace(TraceEvent::PasteCancel, 0);
    paste_.clear();
    pasteAwaitEmptyRead_ = false;
    pasteHold_ = false;
    pasteHoldUntil_ = 0;
    // A latched pasted character stays: the program may already have seen it.
    pasteLatched_ = false;
}

bool AndroidKeyboardState::pasteActive() const
{
    return !paste_.empty() || pasteLatched_ || pasteHold_ || pasteAwaitEmptyRead_;
}

size_t AndroidKeyboardState::pasteRemaining() const
{
    return paste_.size() + (pasteLatched_ ? 1 : 0);
}

void AndroidKeyboardState::reset()
{
    cancelPaste();
    keycode_ = 0;
    lastCharacter_ = 0;
    lastCharacterValid_ = false;
    std::queue<uint8_t>().swap(keys_);
    keyWasRead_ = false;
    releaseAll();
}

bool AndroidKeyboardState::anyCharacterKeyHeld() const
{
    return latestHeldCharacterToken() != 0;
}

bool AndroidKeyboardState::shiftHeld() const
{
    return std::any_of(
        heldKeys_.begin(),
        heldKeys_.end(),
        [](const auto &entry) {
            return entry.second.logicalKey == kAndroidKeyLeftShift ||
                entry.second.logicalKey == kAndroidKeyRightShift;
        });
}

bool AndroidKeyboardState::ctrlHeld() const
{
    return std::any_of(
        heldKeys_.begin(),
        heldKeys_.end(),
        [](const auto &entry) {
            return entry.second.logicalKey == kAndroidKeyCtrl;
        });
}

uint8_t AndroidKeyboardState::keycode() const
{
    return keycode_;
}

uint8_t AndroidKeyboardState::snapshotKey() const
{
    return keys_.empty() ? keycode_ : keys_.front();
}

bool AndroidKeyboardState::keyWaiting() const
{
    return !keys_.empty();
}

void AndroidKeyboardState::loadSnapshot(
    uint8_t key,
    bool keyWaiting)
{
    reset();
    keycode_ = key;
    lastCharacter_ = key;
    lastCharacterValid_ = true;
    if (keyWaiting)
        addCharacter(key);
}

