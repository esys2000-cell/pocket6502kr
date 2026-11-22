package com.rainbowdev.pocket.core

/**
 * The joystick a keyboard's profiles drive, with their strips' stick and a
 * game controller ([KeyboardLayout.joystick]): what decides how many of a
 * controller's D-pad and sticks can drive it at once.
 */
enum class JoystickKind {
    /** A position, one X and one Y (the Apple's): only one input can hold it. */
    ANALOGUE,

    /** Eight directions, each pushed or not (the C64's, the Atari's): any input can push them. */
    DIGITAL
}
