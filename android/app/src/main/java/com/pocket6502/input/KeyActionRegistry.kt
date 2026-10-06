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

    /** Characters offered by the palette's ⇧ SHIFT mode, the same on every model. */
    const val SHIFTED_CHARACTERS = "!@#$%^&*()_+:\"<>?{}|~"

    /** The unshifted key for each of [SHIFTED_CHARACTERS], as on the Apple IIe keyboard. */
    private const val SHIFTED_FROM = "1234567890-=;',./[]\\`"

    /**
     * Default label for a shifted character's key, e.g. "!" → "⇧1", or null
     * if [action] isn't one of [SHIFTED_CHARACTERS].
     */
    fun shiftedLabel(action: String): String? {
        if (action.length != 1) return null
        val index = SHIFTED_CHARACTERS.indexOf(action[0])
        return if (index < 0) null else "⇧" + SHIFTED_FROM[index]
    }

    /** The raw control character for Ctrl+[letter], e.g. 'S' → "\u0013". */
    fun ctrlAction(letter: Char): String = (letter.uppercaseChar().code and 0x1F).toChar().toString()

    /** True for single-character actions that are control codes (Ctrl-@ … Ctrl-_). */
    fun isControlCharacter(action: String?): Boolean =
        action != null && action.length == 1 && action[0].code < 0x20

    /**
     * How an action is shown when there's no label: control codes as "^S",
     * everything else as-is.
     */
    fun displayLabel(action: String): String =
        if (isControlCharacter(action)) "^" + (action[0].code + 0x40).toChar() else action
}
