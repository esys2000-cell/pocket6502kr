package com.rainbowdev.pocket.core

import kotlin.math.atan2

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
        /**
         * A stick at [x], [y] (−1 to 1, y down the screen, its dead zone
         * already at 0, 0) as eight ways: the angle in 45° slices, each
         * centred on its direction.
         */
        fun ofAxes(x: Float, y: Float): JoystickState {
            if (x == 0f && y == 0f) return NONE
            val degrees = (Math.toDegrees(atan2(y.toDouble(), x.toDouble())) + 360.0) % 360.0
            return SLICES[(((degrees + 22.5) % 360.0) / 45.0).toInt()]
        }

        val NONE = JoystickState(0)
        val UP = JoystickState(1)
        val DOWN = JoystickState(2)
        val LEFT = JoystickState(4)
        val RIGHT = JoystickState(8)
        val FIRE = JoystickState(16)

        /** Clockwise from east, as [ofAxes] slices them. */
        private val SLICES = listOf(
            RIGHT, DOWN + RIGHT, DOWN, DOWN + LEFT, LEFT, UP + LEFT, UP, UP + RIGHT
        )
    }
}
