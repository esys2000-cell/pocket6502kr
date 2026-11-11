package com.rainbowdev.pocket.core

/**
 * What the app's mouse drives on a model ([MachineModel.mouse]): the
 * touchpads (the picture's and the strips'), MOUSE BUTTON and a captured
 * real mouse all move it ([MousePort]).
 */
sealed interface MouseHardware {
    /** Part of the machine, so always in (the IIgs's ADB mouse). */
    data object BuiltIn : MouseHardware

    /**
     * One of [devices] plugged into the joystick port the stick isn't in,
     * so in only while one is. SYS names the choice [title] ("MOUSE OR
     * PADDLES": the C64's 1351 and paddles).
     */
    data class InPort(val title: String, val devices: List<PortDeviceChoice>) : MouseHardware {
        init {
            require(devices.isNotEmpty()) { "a port takes one device or more" }
            require(devices.distinctBy { it.index }.size == devices.size) { "two devices share an index" }
        }

        /** The device kept as [index], or null if none of these is. */
        fun of(index: Int?): PortDeviceChoice? = devices.firstOrNull { it.index == index }
    }
}
