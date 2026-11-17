package com.rainbowdev.pocket.core

/**
 * A keyboard's profiles may place controls for its models' devices
 * ([KeyboardLayout.deviceControls]): those driving each of [inputs] (the
 * mouse's touchpad and buttons, the dial and its fire). The editor groups
 * them under [title] ("MOUSE", the C64's "MOUSE OR PADDLES"). [ModelCatalog]
 * checks [inputs] against what the models' hardware takes ([MachineModel.deviceInputs]).
 *
 * [mouseButtons] names the mouse's buttons, button n being [MouseButtons]'
 * bit n: one control each. A mouse has at least one; without the mouse, none.
 */
data class DeviceControls(
    val title: String,
    val inputs: Set<PortInput>,
    val mouseButtons: List<String> = emptyList()
) {
    init {
        require(inputs.isNotEmpty()) { "$title has controls for at least one input" }
        require(inputs.none { it is PortInput.Stick }) { "$title's controls are for devices, not the sticks" }
        require((PortInput.Mouse in inputs) == mouseButtons.isNotEmpty()) {
            "$title names its mouse's buttons exactly when it has the mouse"
        }
    }

    /** What mouse button [index] is called. */
    fun mouseButton(index: Int): String =
        mouseButtons.getOrNull(index) ?: error("$title's mouse has no button $index among $mouseButtons")

    companion object {
        /** A machine whose only such device is a mouse of one button (the IIgs). */
        val MOUSE = DeviceControls("MOUSE", setOf(PortInput.Mouse), listOf(DeviceControlNames.MOUSE_BUTTON))
    }
}

/** What this keyboard's mouse button [index] is called ([DeviceControls.mouseButtons]). */
fun KeyboardLayout.mouseButton(index: Int): String = checkNotNull(deviceControls) { "$title has no mouse" }.mouseButton(index)

/**
 * What the device controls are called: key labels, at most two lines of
 * eight characters, '\n' between them ([inText] for running text).
 */
object DeviceControlNames {
    const val TOUCHPAD = "TOUCHPAD"
    /** A mouse's one button. */
    const val MOUSE_BUTTON = "MOUSE\nBUTTON"
    /** A two-button mouse's. */
    const val LEFT_BUTTON = "LEFT\nBUTTON"
    const val RIGHT_BUTTON = "RIGHT\nBUTTON"
    const val DIAL = "DIAL"
    const val DIAL_FIRE = "PADDLE\nFIRE"

    /** [label] in running text: its lines joined by a space ("MOUSE BUTTON"). */
    fun inText(label: String): String = label.replace('\n', ' ')
}
