package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.ControlPortHardware
import com.rainbowdev.pocket.core.PortOccupant

/**
 * The Amiga's two control ports, as SYS → CONTROL PORTS shows them, in the
 * A500's manual's words: the mouse in port 1, a joystick in port 2, as
 * games expect; either takes either. Port 1 is the core's libretro port 0,
 * port 2 its port 1 (`amiberry_joyport_order` 12).
 */
object AmigaPorts {
    val PORTS = ControlPortHardware(
        id = "amiga", title = "CONTROL PORTS", portNames = listOf("PORT 1", "PORT 2"), sticks = 1,
        devices = AmigaPortDevice.entries,
        startsWith = listOf(PortOccupant.Device(AmigaPortDevice.MOUSE), PortOccupant.Joystick(0))
    )
}
