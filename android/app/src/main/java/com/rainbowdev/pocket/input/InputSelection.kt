package com.rainbowdev.pocket.input

/**
 * Which input is in use, and every rule for changing it. Plain and immutable,
 * so the screen only calls these and saves the result (unit-tested).
 *
 * - [mode]: SPLIT, FULL, TOUCHSCREEN, CONTROLLER or WORDS.
 * - [keysHidden]: FULL with its keys hidden by the keyboard button. Still
 *   FULL, so the game keeps its size and place.
 * - [returnMode]: FULL pulled down with the keyboard button from SPLIT,
 *   TOUCHSCREEN or CONTROLLER; the button goes back to it. Null when FULL was
 *   chosen in INPUT (or at launch): the button hides and shows the keys
 *   instead. Only ever set in FULL.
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
    fun chooseSplit(): InputSelection = of(InputMode.SPLIT, keysHidden, null)

    /** INPUT → FULL: the keys show, and the button hides and shows them. */
    fun chooseFull(): InputSelection = of(InputMode.FULL_KEYBOARD, keysHidden = false, returnMode = null)

    /** INPUT → TOUCHSCREEN, or a profile put to use from SPLIT or FULL. */
    fun chooseTouchscreen(): InputSelection = of(InputMode.TOUCHSCREEN, keysHidden, null)

    /** INPUT → CONTROLLER, or YES in the "Controller found" dialog. */
    fun chooseController(): InputSelection = of(InputMode.CONTROLLER, keysHidden, null)

    /** INPUT → WORDS. */
    fun chooseWords(): InputSelection = of(InputMode.WORDS, keysHidden, null)

    /**
     * A profile put to use, or opened in the editor: TOUCHSCREEN, unless the
     * profile is already in use (TOUCHSCREEN or CONTROLLER), which stays.
     */
    fun playProfile(): InputSelection = if (mode.usesProfile) this else chooseTouchscreen()

    /**
     * The keyboard button. From SPLIT, TOUCHSCREEN or CONTROLLER it pulls
     * FULL down; then it goes back (to TOUCHSCREEN only while
     * [profileAvailable], otherwise SPLIT; CONTROLLER always, as it needs no
     * profile). In a FULL chosen in INPUT it hides and shows the keys.
     */
    fun keyboardButton(profileAvailable: Boolean): InputSelection {
        val back = returnMode
        return when {
            mode != InputMode.FULL_KEYBOARD -> of(InputMode.FULL_KEYBOARD, keysHidden = false, returnMode = mode)
            back == InputMode.TOUCHSCREEN && profileAvailable -> of(InputMode.TOUCHSCREEN, keysHidden, null)
            back == InputMode.CONTROLLER -> of(InputMode.CONTROLLER, keysHidden, null)
            back == InputMode.WORDS -> of(InputMode.WORDS, keysHidden, null)
            back != null -> of(InputMode.SPLIT, keysHidden, null)
            else -> of(mode, !keysHidden, null)
        }
    }

    /**
     * The Apple model changed keyboard family (II/II+ ↔ IIe). Profiles belong
     * to one family, so TOUCHSCREEN, in use or to go back to, becomes SPLIT.
     * CONTROLLER stays: without a profile it plays the built-in buttons.
     */
    fun familyChanged(): InputSelection = when {
        mode == InputMode.TOUCHSCREEN -> of(InputMode.SPLIT, keysHidden, null)
        returnMode == InputMode.TOUCHSCREEN -> of(mode, keysHidden, InputMode.SPLIT)
        else -> this
    }

    /**
     * TOUCHSCREEN is in use but there's no profile to show (deleted, or none
     * yet). CONTROLLER stays: it plays the built-in buttons.
     */
    fun profileMissing(): InputSelection =
        if (mode == InputMode.TOUCHSCREEN) of(InputMode.SPLIT, keysHidden, null) else this

    /**
     * A save state's input ([SavedControls.inputMode] and
     * [SavedControls.fullReturnMode]); unknown or missing names keep the
     * current input. A pulled-down keyboard comes back with its keys showing.
     */
    fun restored(savedMode: String?, savedReturn: String?): InputSelection {
        val mode = parseSaveState(savedMode) ?: return this
        val back = parseSaveState(savedReturn)?.takeIf { mode == InputMode.FULL_KEYBOARD }
        return of(mode, keysHidden = if (back != null) false else keysHidden, returnMode = back)
    }

    /** The input to bring back with a save state's profile: TOUCHSCREEN or CONTROLLER. */
    val usesProfile: Boolean get() = mode.usesProfile || returnMode?.usesProfile == true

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

        /**
         * A mode's name as it's saved now. Settings saying CUSTOM (the old
         * name for TOUCHSCREEN) or VIEWPORT_KEYBOARD (SPLIT) are renamed by
         * settings steps 2 and 5 before this runs.
         */
        fun parse(name: String?): InputMode? = InputMode.entries.firstOrNull { it.name == name }

        /**
         * A save state's mode name. TOUCHSCREEN was called CUSTOM until
         * 2026-10-28, and SPLIT VIEWPORT_KEYBOARD until 2026-11-02. Save
         * states are never rewritten (settings steps don't touch them), so
         * the old names stay readable here for good.
         */
        private fun parseSaveState(name: String?): InputMode? = when (name) {
            "CUSTOM" -> InputMode.TOUCHSCREEN
            "VIEWPORT_KEYBOARD" -> InputMode.SPLIT
            else -> parse(name)
        }
    }
}
