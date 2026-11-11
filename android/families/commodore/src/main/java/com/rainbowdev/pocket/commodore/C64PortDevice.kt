package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.MouseControlNames
import com.rainbowdev.pocket.core.PortDeviceChoice
import com.rainbowdev.pocket.core.PortInput

/** What SYS → CONTROL PORTS plugs into a C64's port beside the joystick ([C64Model.PORTS]). */
enum class C64PortDevice(
    override val index: Int,
    override val storedName: String,
    override val label: String,
    override val input: PortInput,
    override val controlNames: MouseControlNames,
    /** VICE's JoyPortNDevice for it, as vice-libretro's `vice_joyportN_device`. */
    val viceDevice: String,
    /** Its mouse buttons, which the core reads as libretro's mouse's; none when it takes no mouse. */
    val buttons: Int
) : PortDeviceChoice {
    MOUSE_1351(0, "1351", "1351 MOUSE", PortInput.Mouse, MouseControlNames.MOUSE, viceDevice = "3", buttons = 2),
    /**
     * The dial turns paddle 1 and fires it. Its names wait for P4, where
     * the strip's button fires paddle 1 too (SHARED_MODULES_DESIGN.md 9.14.1).
     */
    PADDLES(
        1, "paddles", "PADDLES", PortInput.Dial, MouseControlNames(touchpad = "PADDLE", button = "PADDLE\nFIRE"),
        viceDevice = "2", buttons = 0
    );

    companion object {
        /** The controls editor's name for the touchpads and buttons that drive them. */
        const val TITLE = "MOUSE OR PADDLES"

        fun of(index: Int): C64PortDevice = entries.firstOrNull { it.index == index } ?: error("no C64 port device $index")
    }
}
