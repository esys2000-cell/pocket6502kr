package com.pocket6502.input

/**
 * Canonical Pocket6502 keyboard-action vocabulary.
 *
 * Physical key semantics come from the Apple II keyboard documented in
 * Understanding the Apple IIe. Native codes and Apple-button mappings mirror
 * the Android keyboard and Paddle adapters used by the AppleWin core.
 * Layout JSON files reference these stable action IDs but remain free to
 * choose their own key IDs, labels, geometry, and ordering.
 */
enum class KeyActionCategory {
    CHARACTER,
    NAVIGATION,
    MODIFIER,
    SYSTEM,
    APPLE_BUTTON,
    REPEAT,
    PLACEHOLDER
}

enum class AppleKeyboardFamily {
    APPLE_II,
    APPLE_IIE;

    companion object {
        fun fromModelIndex(modelIndex: Int): AppleKeyboardFamily =
            if (modelIndex <= 1) APPLE_II else APPLE_IIE
    }
}

enum class KeyActionBehavior {
    CHARACTER,
    KEY,
    MOMENTARY_MODIFIER,
    TOGGLE_MODIFIER,
    PADDLE_BUTTON,
    REPEAT,
    NONE
}

data class KeyActionMetadata(
    val action: String,
    val category: KeyActionCategory,
    val behavior: KeyActionBehavior,
    val nativeCode: Int? = null,
    val paddleButton: Int? = null,
    val supportedFamilies: Set<AppleKeyboardFamily> = AppleKeyboardFamily.entries.toSet()
) {
    val belongsInSpecialPalette: Boolean
        get() = category != KeyActionCategory.CHARACTER
}

object KeyActionRegistry {
    private val registered = listOf(
        KeyActionMetadata("ESC", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata(
            "TAB",
            KeyActionCategory.SYSTEM,
            KeyActionBehavior.KEY,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_IIE)
        ),
        KeyActionMetadata(
            "CTRL",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.MOMENTARY_MODIFIER,
            nativeCode = 0x103
        ),
        KeyActionMetadata(
            "LSHIFT",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.MOMENTARY_MODIFIER,
            nativeCode = 0x101
        ),
        KeyActionMetadata(
            "RSHIFT",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.MOMENTARY_MODIFIER,
            nativeCode = 0x102
        ),
        KeyActionMetadata(
            "CAPS",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.TOGGLE_MODIFIER,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_IIE)
        ),
        KeyActionMetadata("SPC", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata("RET", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata(
            "DEL",
            KeyActionCategory.SYSTEM,
            KeyActionBehavior.KEY,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_IIE)
        ),
        KeyActionMetadata(
            "OPEN_APPLE",
            KeyActionCategory.APPLE_BUTTON,
            KeyActionBehavior.PADDLE_BUTTON,
            paddleButton = 0,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_IIE)
        ),
        KeyActionMetadata(
            "SOLID_APPLE",
            KeyActionCategory.APPLE_BUTTON,
            KeyActionBehavior.PADDLE_BUTTON,
            paddleButton = 1,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_IIE)
        ),
        KeyActionMetadata(
            "REPT",
            KeyActionCategory.REPEAT,
            KeyActionBehavior.REPEAT,
            nativeCode = 0x100,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_II)
        ),
        KeyActionMetadata("←", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata("→", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata(
            "↑",
            KeyActionCategory.NAVIGATION,
            KeyActionBehavior.KEY,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_IIE)
        ),
        KeyActionMetadata(
            "↓",
            KeyActionCategory.NAVIGATION,
            KeyActionBehavior.KEY,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_IIE)
        ),
        KeyActionMetadata("NONE", KeyActionCategory.PLACEHOLDER, KeyActionBehavior.NONE)
    ).associateBy(KeyActionMetadata::action)

    fun metadata(action: String?): KeyActionMetadata? {
        if (action == null) return null
        registered[action]?.let { return it }
        return action
            .takeIf { it.length == 1 && it[0].code in 0x00..0x7f }
            ?.let {
                KeyActionMetadata(
                    action = action,
                    category = KeyActionCategory.CHARACTER,
                    behavior = KeyActionBehavior.CHARACTER
                )
            }
    }

    fun isValid(action: String?): Boolean = metadata(action) != null

    fun isSupported(action: String?, family: AppleKeyboardFamily): Boolean =
        metadata(action)?.supportedFamilies?.contains(family) == true

    fun paletteLabel(action: String, text: String): String = when (action) {
        "LSHIFT" -> "LSHIFT"
        "RSHIFT" -> "RSHIFT"
        else -> text
    }
}
