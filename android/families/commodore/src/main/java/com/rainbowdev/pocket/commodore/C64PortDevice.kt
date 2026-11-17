package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.PortDeviceChoice
import com.rainbowdev.pocket.core.PortInput

/** What SYS → CONTROL PORTS plugs into a C64's port beside the joystick ([C64Model.PORTS]). */
enum class C64PortDevice(
    override val index: Int,
    override val storedName: String,
    override val label: String,
    override val shortLabel: String,
    override val input: PortInput,
    /** VICE's JoyPortNDevice for it, as vice-libretro's `vice_joyportN_device`. */
    val viceDevice: String,
    /** Its mouse buttons, which the core reads as libretro's mouse's; none when it takes no mouse. */
    val buttons: Int
) : PortDeviceChoice {
    MOUSE_1351(0, "1351", "1351 MOUSE", "MOUSE", PortInput.Mouse, viceDevice = "3", buttons = 2),
    /** The dial turns paddle 1, and the dial's fire fires it. */
    PADDLES(1, "paddles", "PADDLES", "PADDLES", PortInput.Dial, viceDevice = "2", buttons = 0);

    companion object {
        /** The controls editor's heading for the controls that drive them: the touchpad and mouse buttons, the dial and its fire. */
        const val TITLE = "MOUSE OR PADDLES"

        fun of(index: Int): C64PortDevice = entries.firstOrNull { it.index == index } ?: error("no C64 port device $index")
    }
}
