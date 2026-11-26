package com.rainbowdev.pocket.core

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
    /**
     * One of the machine's own keys, pressed as a [Key], with a light the
     * machine keeps ([KeyboardNow.lit]): the Atari's CAPS, lit while its OS
     * types capitals.
     */
    data object LitByMachine : KeyActionBehavior
    /** Down while held (CTRL, SHIFT). */
    data object MomentaryModifier : KeyActionBehavior
    /** Each press flips it (CAPS LOCK). */
    data object ToggleModifier : KeyActionBehavior
    /**
     * A locking key: pressed, it stays down at the machine; pressed again, it
     * comes up (the C64's SHIFT LOCK, a key that latches mechanically).
     */
    data object Lock : KeyActionBehavior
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

    /**
     * The key that flips the app's CAPS LOCK on this keyboard
     * ([KeyActionBehavior.ToggleModifier]); null when it has none, its CAPS
     * the machine's own key (the Amiga's, the Atari's).
     */
    val capsLock: String? = actions.firstOrNull { it.behavior == KeyActionBehavior.ToggleModifier }?.action

    /**
     * What kind of key [action] is: one of this keyboard's named keys, or any
     * ASCII character (whether the keyboard can type that character is
     * [KeyboardLayout.has]'s to say); null for a named key it hasn't got.
     */
    fun metadata(action: String?): KeyActionMetadata? =
        action?.let { byName[it] ?: KeyActionRegistry.character(it) }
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
