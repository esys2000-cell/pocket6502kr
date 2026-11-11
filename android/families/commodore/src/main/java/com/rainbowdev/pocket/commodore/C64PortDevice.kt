package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.PortDeviceChoice

/** What SYS → MOUSE OR PADDLES plugs into the C64's port the stick isn't in. */
enum class C64PortDevice(override val index: Int, override val label: String) : PortDeviceChoice {
    MOUSE_1351(0, "1351 MOUSE"),
    PADDLES(1, "PADDLES");

    companion object {
        fun of(index: Int): C64PortDevice = entries.firstOrNull { it.index == index } ?: error("no C64 port device $index")
    }
}
