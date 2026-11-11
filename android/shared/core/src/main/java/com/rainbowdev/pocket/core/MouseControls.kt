package com.rainbowdev.pocket.core

/**
 * A keyboard's profiles may place touchpads and mouse buttons
 * ([KeyboardLayout.mouseControls]); the editor groups them under [title]
 * ("MOUSE", the C64's "MOUSE OR PADDLES").
 */
data class MouseControls(val title: String) {
    companion object {
        /** A machine whose only such device is a mouse (the IIgs). */
        val MOUSE = MouseControls("MOUSE")
    }
}

/**
 * What a touchpad and a mouse button on the strips read, as the device
 * they drive now names them ([PortDeviceChoice.controlNames]). Key labels:
 * at most two lines of eight characters, '\n' between them.
 */
data class MouseControlNames(val touchpad: String, val button: String) {
    /** [touchpad] in running text: its lines joined by a space. */
    val touchpadInText: String get() = touchpad.replace('\n', ' ')
    /** [button] in running text ("MOUSE BUTTON"). */
    val buttonInText: String get() = button.replace('\n', ' ')

    companion object {
        /** A mouse's: the IIgs's, the C64's 1351, and the editor's (no device in mind). */
        val MOUSE = MouseControlNames(touchpad = "TOUCHPAD", button = "MOUSE\nBUTTON")
    }
}
