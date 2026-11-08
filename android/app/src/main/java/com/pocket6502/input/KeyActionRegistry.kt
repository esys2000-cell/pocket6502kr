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

sealed interface KeyActionBehavior {
    data object Character : KeyActionBehavior
    data object Key : KeyActionBehavior
    /** Down while held (CTRL, SHIFT). */
    data object MomentaryModifier : KeyActionBehavior
    /** Each press flips it (CAPS LOCK). */
    data object ToggleModifier : KeyActionBehavior
    /**
     * One of the machine's buttons, from 0, held while pressed. The engine
     * decides what it is: the Apple IIe's Open and Solid Apple are fire
     * buttons 0 / 1, the IIgs's Command and Option keys.
     */
    data class MachineButton(val index: Int) : KeyActionBehavior
    data object Repeat : KeyActionBehavior
    data object None : KeyActionBehavior

    /** Pressed with another key (the modifiers, the II's REPT), so SPLIT lets it wait for the next. */
    val goesWithNext: Boolean get() = this == MomentaryModifier || this == Repeat
}

data class KeyActionMetadata(
    val action: String,
    val category: KeyActionCategory,
    val behavior: KeyActionBehavior
) {
    val belongsInSpecialPalette: Boolean
        get() = category != KeyActionCategory.CHARACTER
}

/**
 * A keyboard's actions ([KeyboardLayout.actions]): the [KeyActionRegistry.SHARED]
 * ones it has, its family's own, and any ASCII character.
 */
class KeyActions(actions: List<KeyActionMetadata>) {
    private val byName = actions.associateBy(KeyActionMetadata::action)

    /** What [action] is on this keyboard; null when it has no such key. */
    fun metadata(action: String?): KeyActionMetadata? =
        action?.let { byName[it] ?: KeyActionRegistry.character(it) }

    fun has(action: String?): Boolean = metadata(action) != null
}

object KeyActionRegistry {
    /** Actions any keyboard may have; each keyboard says which it has ([KeyboardLayout.actions]). */
    val SHARED = listOf(
        KeyActionMetadata("ESC", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("TAB", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("CTRL", KeyActionCategory.MODIFIER, KeyActionBehavior.MomentaryModifier),
        KeyActionMetadata("LSHIFT", KeyActionCategory.MODIFIER, KeyActionBehavior.MomentaryModifier),
        KeyActionMetadata("RSHIFT", KeyActionCategory.MODIFIER, KeyActionBehavior.MomentaryModifier),
        KeyActionMetadata("CAPS", KeyActionCategory.MODIFIER, KeyActionBehavior.ToggleModifier),
        KeyActionMetadata("SPC", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("RET", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("DEL", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("←", KeyActionCategory.NAVIGATION, KeyActionBehavior.Key),
        KeyActionMetadata("→", KeyActionCategory.NAVIGATION, KeyActionBehavior.Key),
        KeyActionMetadata("↑", KeyActionCategory.NAVIGATION, KeyActionBehavior.Key),
        KeyActionMetadata("↓", KeyActionCategory.NAVIGATION, KeyActionBehavior.Key),
        KeyActionMetadata("NONE", KeyActionCategory.PLACEHOLDER, KeyActionBehavior.None)
    )

    /** [action] as a character key: any one ASCII character; null for anything else. */
    fun character(action: String): KeyActionMetadata? =
        action.takeIf { it.length == 1 && it[0].code in 0x00..0x7f }
            ?.let { KeyActionMetadata(it, KeyActionCategory.CHARACTER, KeyActionBehavior.Character) }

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
