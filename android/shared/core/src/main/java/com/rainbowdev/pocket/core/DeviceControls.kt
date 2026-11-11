package com.rainbowdev.pocket.core

/**
 * A keyboard's profiles may place controls for its models' devices
 * ([KeyboardLayout.deviceControls]): those driving each of [inputs] (the
 * mouse's touchpad and button, the dial and its fire). The editor groups
 * them under [title] ("MOUSE", the C64's "MOUSE OR PADDLES"). [ModelCatalog]
 * checks [inputs] against what the models' hardware takes ([MachineModel.deviceInputs]).
 */
data class DeviceControls(val title: String, val inputs: Set<PortInput>) {
    init {
        require(inputs.isNotEmpty()) { "$title has controls for at least one input" }
        require(inputs.none { it is PortInput.Stick }) { "$title's controls are for devices, not the sticks" }
    }

    companion object {
        /** A machine whose only such device is a mouse (the IIgs). */
        val MOUSE = DeviceControls("MOUSE", setOf(PortInput.Mouse))
    }
}

/**
 * What the device controls are called: key labels, at most two lines of
 * eight characters, '\n' between them ([inText] for running text).
 */
object DeviceControlNames {
    const val TOUCHPAD = "TOUCHPAD"
    const val MOUSE_BUTTON = "MOUSE\nBUTTON"
    const val DIAL = "DIAL"
    const val DIAL_FIRE = "PADDLE\nFIRE"

    /** [label] in running text: its lines joined by a space ("MOUSE BUTTON"). */
    fun inText(label: String): String = label.replace('\n', ' ')
}
