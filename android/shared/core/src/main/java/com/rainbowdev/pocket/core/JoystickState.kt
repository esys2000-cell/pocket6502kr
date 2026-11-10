package com.rainbowdev.pocket.core

/**
 * What a digital joystick has held: its directions and fire button, as one
 * mask. Set whole each time ([DigitalJoysticks.set]), so a lost change can't
 * leave a direction held.
 */
@JvmInline
value class JoystickState(val mask: Int) {
    /** Everything in [held] is held. */
    fun isHeld(held: JoystickState): Boolean = mask and held.mask == held.mask

    operator fun plus(other: JoystickState) = JoystickState(mask or other.mask)

    companion object {
        val NONE = JoystickState(0)
        val UP = JoystickState(1)
        val DOWN = JoystickState(2)
        val LEFT = JoystickState(4)
        val RIGHT = JoystickState(8)
        val FIRE = JoystickState(16)
    }
}
