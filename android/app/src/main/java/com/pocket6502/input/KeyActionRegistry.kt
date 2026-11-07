package com.pocket6502.input

/**
 * The keyboard-action vocabulary: the names profiles, layouts and controller
 * maps store. Layout JSON files reference these stable action IDs but remain
 * free to choose their own key IDs, labels, geometry, and ordering. What an
 * action sends is its keyboard's ([KeyboardLayout.encode]).
 */
enum class KeyActionCategory {
    CHARACTER,
    NAVIGATION,
    MODIFIER,
    SYSTEM,
    MACHINE_BUTTON,
    REPEAT,
    PLACEHOLDER
}

enum class KeyActionBehavior {
    CHARACTER,
    KEY,
    MOMENTARY_MODIFIER,
    TOGGLE_MODIFIER,
    /**
     * One of the machine's buttons ([KeyActionMetadata.machineButton]), held
     * while pressed. The engine decides what it is: the Apple IIe's Open and
     * Solid Apple are fire buttons 0 / 1, the IIgs's Command and Option keys.
     */
    MACHINE_BUTTON,
    REPEAT,
    NONE
}

data class KeyActionMetadata(
    val action: String,
    val category: KeyActionCategory,
    val behavior: KeyActionBehavior,
    /** [KeyActionBehavior.MACHINE_BUTTON]: which button, from 0. */
    val machineButton: Int? = null
) {
    val belongsInSpecialPalette: Boolean
        get() = category != KeyActionCategory.CHARACTER
}

object KeyActionRegistry {
    /** Actions any keyboard may have; each keyboard says which it has ([KeyboardLayout.has]). */
    private val SHARED = listOf(
        KeyActionMetadata("ESC", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata("TAB", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata("CTRL", KeyActionCategory.MODIFIER, KeyActionBehavior.MOMENTARY_MODIFIER),
        KeyActionMetadata("LSHIFT", KeyActionCategory.MODIFIER, KeyActionBehavior.MOMENTARY_MODIFIER),
        KeyActionMetadata("RSHIFT", KeyActionCategory.MODIFIER, KeyActionBehavior.MOMENTARY_MODIFIER),
        KeyActionMetadata("CAPS", KeyActionCategory.MODIFIER, KeyActionBehavior.TOGGLE_MODIFIER),
        KeyActionMetadata("SPC", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata("RET", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata("DEL", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata("←", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata("→", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata("↑", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata("↓", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata("NONE", KeyActionCategory.PLACEHOLDER, KeyActionBehavior.NONE)
    )

    private val registered = (SHARED + AppleKeyboardFamily.ACTIONS).associateBy(KeyActionMetadata::action)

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
