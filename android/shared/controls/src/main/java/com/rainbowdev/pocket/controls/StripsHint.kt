package com.rainbowdev.pocket.controls

/**
 * The grey line under the editor's palette in the TOUCH view: what can be
 * done with the control that's picked. A key placed twice says so first
 * ([duplicateMessage]); then a key the keyboard can't press says it does
 * nothing; then each kind of control says what its gestures do.
 * (The CONTROLLER view's line is [ControllerViewState.hint].)
 */
internal object StripsHint {
    fun of(
        selected: CustomControl?,
        unpressable: List<UnpressableKey>,
        duplicateMessage: String,
        /** The keyboard's machine, as the screen names it ("Commodore 64"). */
        machine: String
    ): String = duplicateMessage.ifBlank {
        when {
            selected == null -> ""
            selected.id in unpressable.stripControls -> "NOT VALID ON THE ${machine.uppercase()}: IT DOES NOTHING"
            else -> when (selected.type) {
                CustomControlType.KEY -> "TAP $PENCIL_TOKEN TO RENAME THE KEY"
                CustomControlType.DPAD -> "TAP A D-PAD KEY TO REMOVE IT · ⚙ CENTRE SETTINGS"
                CustomControlType.TOUCHPAD -> "⚙ SENSITIVITY AND ACCELERATION"
                else -> ""
            }
        }
    }
}
