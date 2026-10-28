package com.pocket6502.core

/**
 * Which input is in use, and every rule for changing it. Plain and immutable,
 * so the screen only calls these and saves the result (unit-tested).
 *
 * - [mode]: SPLIT, FULL or CUSTOM.
 * - [keysHidden]: FULL with its keys hidden by the keyboard button. Still
 *   FULL, so the game keeps its size and place.
 * - [returnMode]: FULL pulled down with the keyboard button from SPLIT or
 *   CUSTOM; the button goes back to it. Null when FULL was chosen in INPUT
 *   (or at launch): the button hides and shows the keys instead. Only ever
 *   set in FULL.
 */
class InputSelection private constructor(
    val mode: InputMode,
    val keysHidden: Boolean,
    val returnMode: InputMode?
) {
    /** The Full keyboard's keys are on screen. */
    val keysShowing: Boolean get() = mode == InputMode.FULL_KEYBOARD && !keysHidden

    /** The keyboard was pulled down with the button, which goes back. */
    val pulledDown: Boolean get() = returnMode != null

    /** INPUT → SPLIT. */
    fun chooseSplit(): InputSelection = of(InputMode.VIEWPORT_KEYBOARD, keysHidden, null)

    /** INPUT → FULL: the keys show, and the button hides and shows them. */
    fun chooseFull(): InputSelection = of(InputMode.FULL_KEYBOARD, keysHidden = false, returnMode = null)

    /** INPUT → CUSTOM, the custom editor, or a profile put to use. */
    fun chooseCustom(): InputSelection = of(InputMode.CUSTOM, keysHidden, null)

    /**
     * The keyboard button. From SPLIT or CUSTOM it pulls FULL down; then it
     * goes back (to CUSTOM only while [customAvailable], otherwise SPLIT). In
     * a FULL chosen in INPUT it hides and shows the keys.
     */
    fun keyboardButton(customAvailable: Boolean): InputSelection {
        val back = returnMode
        return when {
            mode != InputMode.FULL_KEYBOARD -> of(InputMode.FULL_KEYBOARD, keysHidden = false, returnMode = mode)
            back == InputMode.CUSTOM && customAvailable -> of(InputMode.CUSTOM, keysHidden, null)
            back != null -> of(InputMode.VIEWPORT_KEYBOARD, keysHidden, null)
            else -> of(mode, !keysHidden, null)
        }
    }

    /**
     * The Apple model changed keyboard family (II/II+ ↔ IIe). Profiles belong
     * to one family, so CUSTOM, in use or to go back to, becomes SPLIT.
     */
    fun familyChanged(): InputSelection = when {
        mode == InputMode.CUSTOM -> of(InputMode.VIEWPORT_KEYBOARD, keysHidden, null)
        returnMode == InputMode.CUSTOM -> of(mode, keysHidden, InputMode.VIEWPORT_KEYBOARD)
        else -> this
    }

    /** CUSTOM is in use but there's no profile to show (deleted, or none yet). */
    fun customProfileMissing(): InputSelection =
        if (mode == InputMode.CUSTOM) of(InputMode.VIEWPORT_KEYBOARD, keysHidden, null) else this

    /**
     * A save state's input ([SavedControls.inputMode] and
     * [SavedControls.fullReturnMode]); unknown or missing names keep the
     * current input. A pulled-down keyboard comes back with its keys showing.
     */
    fun restored(savedMode: String?, savedReturn: String?): InputSelection {
        val mode = parse(savedMode) ?: return this
        val back = parse(savedReturn)?.takeIf { mode == InputMode.FULL_KEYBOARD }
        return of(mode, keysHidden = if (back != null) false else keysHidden, returnMode = back)
    }

    /** The input to bring back with a save state's profile, if it's CUSTOM. */
    val usesCustom: Boolean get() = mode == InputMode.CUSTOM || returnMode == InputMode.CUSTOM

    override fun equals(other: Any?): Boolean =
        other is InputSelection && other.mode == mode && other.keysHidden == keysHidden && other.returnMode == returnMode

    override fun hashCode(): Int = (mode.hashCode() * 31 + keysHidden.hashCode()) * 31 + (returnMode?.hashCode() ?: 0)

    override fun toString(): String = "InputSelection($mode, keysHidden=$keysHidden, returnMode=$returnMode)"

    companion object {
        /** The first time the app opens: FULL, keys hidden. */
        val FIRST_LAUNCH = InputSelection(InputMode.FULL_KEYBOARD, keysHidden = true, returnMode = null)

        /**
         * Builds one, keeping the rule that only FULL goes back, and never to
         * FULL. Use for saved values too: a bad combination can't get in.
         */
        fun of(mode: InputMode, keysHidden: Boolean, returnMode: InputMode?): InputSelection = InputSelection(
            mode,
            keysHidden,
            returnMode?.takeIf { mode == InputMode.FULL_KEYBOARD && it != InputMode.FULL_KEYBOARD }
        )

        fun parse(name: String?): InputMode? = name?.let { n -> InputMode.entries.firstOrNull { it.name == n } }
    }
}
