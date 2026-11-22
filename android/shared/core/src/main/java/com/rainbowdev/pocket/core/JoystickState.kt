package com.rainbowdev.pocket.core

import kotlin.math.abs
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
         * already at 0, 0) as eight ways, the way a real stick's switches
         * close: up, down, left and right each take a [STRAIGHT]° slice and
         * a diagonal the narrower one between, so a thumb drifting off
         * straight doesn't press a second direction (walking right in a
         * game where up and right jumps). The directions [held] stay held
         * until the stick is [STAY]° past their slice, so a thumb resting
         * on an edge can't flicker between two.
         */
        fun ofAxes(x: Float, y: Float, held: JoystickState): JoystickState {
            if (x == 0f && y == 0f) return NONE
            val degrees = (Math.toDegrees(atan2(y.toDouble(), x.toDouble())) + 360.0) % 360.0
            val ways = JoystickState(held.mask and FIRE.mask.inv())
            val kept = SLICES.indexOf(ways).takeIf { it >= 0 && offBy(degrees, it) <= halfSlice(it) + STAY }
            return SLICES[kept ?: SLICES.indices.first { offBy(degrees, it) <= halfSlice(it) }]
        }

        /** The eight directions a stick holds, clockwise from right (y down the screen), as [ofAxes] slices them. */
        val EIGHT_WAYS: List<JoystickState> get() = SLICES

        /** Which way [directions] point, in degrees clockwise from right (y down the screen); null when they aren't one of the [EIGHT_WAYS]. */
        fun degreesOf(directions: JoystickState): Double? = SLICES.indexOf(directions).takeIf { it >= 0 }?.let { it * 45.0 }

        /**
         * The degrees [directions] take as [ofAxes] slices them, clockwise
         * from right (y down the screen), from one edge to the other (right's
         * starts below 0); null when they aren't one of the [EIGHT_WAYS].
         */
        fun sliceOf(directions: JoystickState): ClosedFloatingPointRange<Double>? =
            SLICES.indexOf(directions).takeIf { it >= 0 }?.let { (it * 45.0 - halfSlice(it))..(it * 45.0 + halfSlice(it)) }

        /** Degrees between [degrees] and the middle of slice [index]. */
        private fun offBy(degrees: Double, index: Int): Double =
            abs(degrees - index * 45.0).let { minOf(it, 360.0 - it) }

        /** Half of slice [index]: a straight direction's (even, from east), or a diagonal's, the rest of 90°. */
        private fun halfSlice(index: Int): Double = if (index % 2 == 0) STRAIGHT / 2 else (90.0 - STRAIGHT) / 2

        /** The degrees each of up, down, left and right takes; a diagonal has 90° less this. */
        const val STRAIGHT = 60.0

        /** How many degrees past its slice a held direction stays held. */
        const val STAY = 8.0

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
