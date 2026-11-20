package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPortHardware
import com.rainbowdev.pocket.core.PortOccupant

/**
 * The Atari's controller jacks, as SYS → CONTROLLER JACKS shows them, in
 * Atari's own words: every controller plugs into them, joysticks, paddles
 * and the rest. Each jack is the core's RetroPad of the same number
 * ([AtariMachine.ports]); the app's one stick goes in any of them, and
 * starts in jack 1, which nearly every game reads. Paddles go in any jack
 * too ([AtariPortDevice]).
 */
object AtariPorts {
    /** The XL's and XE's two, on the side of the machine. */
    val XL = ControlPortHardware(
        id = "atari_xl", title = "CONTROLLER JACKS", portNames = listOf("JACK 1", "JACK 2"), sticks = 1,
        devices = AtariPortDevice.entries, startsWith = listOf(PortOccupant.Joystick(0), PortOccupant.Empty)
    )

    /** The 400's and 800's four, along the front. */
    val ORIGINAL = ControlPortHardware(
        id = "atari_800", title = "CONTROLLER JACKS", portNames = listOf("JACK 1", "JACK 2", "JACK 3", "JACK 4"), sticks = 1,
        devices = AtariPortDevice.entries, startsWith = listOf(PortOccupant.Joystick(0), PortOccupant.Empty, PortOccupant.Empty, PortOccupant.Empty)
    )
}
