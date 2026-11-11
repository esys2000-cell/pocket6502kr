package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.MouseControlNames
import com.rainbowdev.pocket.core.PortDeviceChoice

/** What SYS → MOUSE OR PADDLES plugs into the C64's port the stick isn't in. */
enum class C64PortDevice(
    override val index: Int,
    override val label: String,
    override val sticksOff: Boolean,
    override val controlNames: MouseControlNames
) : PortDeviceChoice {
    MOUSE_1351(0, "1351 MOUSE", sticksOff = false, MouseControlNames.MOUSE),
    /** vice-libretro moves neither stick while paddles are in (libretro-mapper.c); a touchpad turns paddle 1. */
    PADDLES(1, "PADDLES", sticksOff = true, MouseControlNames(touchpad = "PADDLE", button = "PADDLE\nFIRE"));

    companion object {
        /** SYS's and the controls editor's name for them together. */
        const val TITLE = "MOUSE OR PADDLES"

        fun of(index: Int): C64PortDevice = entries.firstOrNull { it.index == index } ?: error("no C64 port device $index")
    }
}
