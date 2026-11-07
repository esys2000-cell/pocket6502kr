package com.pocket6502.core

import com.pocket6502.input.AppleKeyboardFamily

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

fun AppleKeyboardFamily.displayName(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "Apple II"
    AppleKeyboardFamily.APPLE_IIE -> "Apple IIe"
    AppleKeyboardFamily.APPLE_IIGS -> "Apple IIgs"
}

fun AppleKeyboardFamily.profileLabel(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "APPLE II"
    AppleKeyboardFamily.APPLE_IIE -> "APPLE IIe"
    AppleKeyboardFamily.APPLE_IIGS -> "APPLE IIgs"
}

fun AppleKeyboardFamily.compatibilityDescription(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "Works with II and II Plus"
    AppleKeyboardFamily.APPLE_IIE -> "Works with IIe Original and IIe Enhanced"
    AppleKeyboardFamily.APPLE_IIGS -> "Works with IIgs"
}

/**
 * The keyboard families of the models offered in SYS > MODEL, in model
 * order: the PROFILES tabs. A family appears with its first model.
 */
fun keyboardFamiliesOf(models: List<AppleModel>): List<AppleKeyboardFamily> =
    models.map { it.keyboardFamily }.distinct()
