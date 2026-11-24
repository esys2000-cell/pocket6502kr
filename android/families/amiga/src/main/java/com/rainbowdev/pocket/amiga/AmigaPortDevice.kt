package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.PortDeviceChoice
import com.rainbowdev.pocket.core.PortInput

/** What SYS → CONTROL PORTS plugs into an Amiga's port beside the joystick ([AmigaPorts]). */
enum class AmigaPortDevice(
    override val index: Int,
    override val storedName: String,
    override val label: String,
    override val shortLabel: String,
    override val input: PortInput,
    /** Its buttons, which the core reads as libretro's mouse's. */
    val buttons: Int
) : PortDeviceChoice {
    /** The Amiga's two-button mouse: in port 1 only, the one PUAE gives libretro's mouse. */
    MOUSE(0, "mouse", "MOUSE", "MOUSE", PortInput.Mouse, buttons = 2) {
        override fun fits(port: Int): Boolean = port == 0
    };

    companion object {
        /** The controls editor's heading for the controls that drive it: the touchpad and the mouse buttons. */
        const val TITLE = "MOUSE"

        fun of(index: Int): AmigaPortDevice = entries.firstOrNull { it.index == index } ?: error("no Amiga port device $index")
    }
}
