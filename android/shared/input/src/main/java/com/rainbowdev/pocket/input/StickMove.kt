package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.JoystickState

/** What moving the joystick did ([KeyInputHandler.setPaddleAxesSource]): where a touch stick draws its knob. */
sealed interface StickMove {
    /** An analogue joystick (or none): it's where it was put. */
    data object AsPut : StickMove

    /** A digital joystick: it holds [directions], none in the middle. */
    data class Holds(val directions: JoystickState) : StickMove
}
