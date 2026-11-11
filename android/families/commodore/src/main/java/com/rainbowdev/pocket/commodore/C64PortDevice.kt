package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.MouseControlNames
import com.rainbowdev.pocket.core.PortDeviceChoice
import com.rainbowdev.pocket.core.PortInput

/** What SYS → CONTROL PORTS plugs into a C64's port beside the joystick ([C64Model.PORTS]). */
enum class C64PortDevice(
    override val index: Int,
    override val storedName: String,
    override val label: String,
    override val controlNames: MouseControlNames,
    /** VICE's JoyPortNDevice for it, as vice-libretro's `vice_joyportN_device`. */
    val viceDevice: String,
    /** Its buttons, which the core reads as libretro's mouse's. */
    val buttons: Int
) : PortDeviceChoice {
    MOUSE_1351(0, "1351", "1351 MOUSE", MouseControlNames.MOUSE, viceDevice = "3", buttons = 2),
    /** A touchpad turns paddle 1. */
    PADDLES(1, "paddles", "PADDLES", MouseControlNames(touchpad = "PADDLE", button = "PADDLE\nFIRE"), viceDevice = "2", buttons = 1);

    /** Both read libretro's mouse in vice-libretro. */
    override val input: PortInput get() = PortInput.Mouse

    companion object {
        /** The controls editor's name for the touchpads and buttons that drive them. */
        const val TITLE = "MOUSE OR PADDLES"

        fun of(index: Int): C64PortDevice = entries.firstOrNull { it.index == index } ?: error("no C64 port device $index")
    }
}
