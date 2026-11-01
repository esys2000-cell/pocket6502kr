package com.pocket6502.core

import com.pocket6502.input.AppleKeyboardFamily

enum class InputMode {
    FULL_KEYBOARD,
    VIEWPORT_KEYBOARD,
    /** INPUT → TOUCHSCREEN: the active profile's touch controls on the strips (a controller works too). */
    TOUCHSCREEN,
    /** INPUT → CONTROLLER: the active profile's controller buttons; the strips are blank. */
    CONTROLLER,
    /** INPUT → WORDS (debug app): 8 big keys, the game's words to tap, RETURN types the command. */
    WORDS
}

/** Plays with the active custom profile: TOUCHSCREEN or CONTROLLER. */
val InputMode.usesProfile: Boolean get() = this == InputMode.TOUCHSCREEN || this == InputMode.CONTROLLER

fun AppleKeyboardFamily.displayName(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "Apple II"
    AppleKeyboardFamily.APPLE_IIE -> "Apple IIe"
}

fun AppleKeyboardFamily.profileLabel(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "APPLE II"
    AppleKeyboardFamily.APPLE_IIE -> "APPLE IIe"
}

fun AppleKeyboardFamily.compatibilityDescription(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "Works with II and II Plus"
    AppleKeyboardFamily.APPLE_IIE -> "Works with IIe Original and IIe Enhanced"
}
