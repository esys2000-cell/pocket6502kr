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
     * A device plugged into a control port ([MachineModel.controlPorts]),
     * so in only while one that takes the mouse is (the C64's 1351 or
     * paddles).
     */
    data object InControlPort : MouseHardware
}
