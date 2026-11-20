package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.PortDeviceChoice
import com.rainbowdev.pocket.core.PortInput

/** What SYS → CONTROLLER PORTS plugs into an Atari's port beside the joystick ([AtariPorts]). */
enum class AtariPortDevice(
    override val index: Int,
    override val storedName: String,
    override val label: String,
    override val shortLabel: String,
    override val input: PortInput,
    /** The core's `atari800_portN_device` for it (patch 0010). */
    val coreDevice: String
) : PortDeviceChoice {
    /** A pair: the dial turns the port's first paddle, and the dial's fire presses its button. */
    PADDLES(0, "paddles", "PADDLES", "PADDLES", PortInput.Dial, coreDevice = "paddles");

    companion object {
        /** The controls editor's heading for the controls that drive them: the dial and its fire. */
        const val TITLE = "PADDLES"

        fun of(index: Int): AtariPortDevice = entries.firstOrNull { it.index == index } ?: error("no Atari port device $index")
    }
}
