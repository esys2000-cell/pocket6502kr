package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPortHardware
import com.rainbowdev.pocket.core.PortOccupant

/**
 * The Atari's controller ports, as SYS → CONTROLLER PORTS shows them, in
 * the XL's and XE's owners' manuals' words: every controller plugs into
 * them, joysticks, paddles and the rest. Each is the core's RetroPad of the same number
 * ([AtariMachine.ports]); the app's one stick goes in any of them, and
 * starts in port 1, which nearly every game reads. Paddles go in any port
 * too ([AtariPortDevice]).
 */
object AtariPorts {
    /** The XL's and XE's two, on the side of the machine. */
    val XL = ControlPortHardware(
        id = "atari_xl", title = "CONTROLLER PORTS", portNames = listOf("PORT 1", "PORT 2"), sticks = 1,
        devices = AtariPortDevice.entries, startsWith = listOf(PortOccupant.Joystick(0), PortOccupant.Empty)
    )

    /** The 400's and 800's four, along the front. */
    val ORIGINAL = ControlPortHardware(
        id = "atari_800", title = "CONTROLLER PORTS", portNames = listOf("PORT 1", "PORT 2", "PORT 3", "PORT 4"), sticks = 1,
        devices = AtariPortDevice.entries, startsWith = listOf(PortOccupant.Joystick(0), PortOccupant.Empty, PortOccupant.Empty, PortOccupant.Empty)
    )
}
