package com.rainbowdev.pocket.input

enum class InputMode {
    FULL_KEYBOARD,
    /** INPUT → SPLIT: layers of the Apple's keys on the strips. Saved as VIEWPORT_KEYBOARD until 2026-11-02. */
    SPLIT,
    /** INPUT → TOUCHSCREEN: the active profile's touch controls on the strips (a controller works too). */
    TOUCHSCREEN,
    /** INPUT → CONTROLLER: the active profile's controller buttons; the strips are blank. */
    CONTROLLER,
    /** INPUT → WORDS: a key per letter, word prediction, RETURN types the command. */
    WORDS
}

/** Plays with the active custom profile: TOUCHSCREEN or CONTROLLER. */
val InputMode.usesProfile: Boolean get() = this == InputMode.TOUCHSCREEN || this == InputMode.CONTROLLER
