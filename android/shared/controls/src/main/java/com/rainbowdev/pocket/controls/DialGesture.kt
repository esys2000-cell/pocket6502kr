package com.rainbowdev.pocket.controls

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * What one finger circling one DIAL does, without any UI code, so every
 * rule can be unit tested. A DIAL makes its own [DialGesture] per touch,
 * starting from where the dial is turned.
 *
 * Rules:
 * - The dial turns by as much as the finger goes round its centre, so it
 *   never jumps to where the finger is. [SWEEP_DEGREES] of finger is the
 *   whole way, 0 to 1.
 * - Clockwise lowers the turn, as a paddle's reading falls when it's
 *   turned clockwise (its resistance falls).
 * - It stops at both ends as a paddle's pot does: going on past an end
 *   leaves it there, and coming back turns it at once.
 * - A finger within [stillWithin] of the centre turns nothing: its angle
 *   there means little. Leaving the middle turns from there, so passing
 *   through the centre doesn't jump the dial.
 */
class DialGesture(turn: Float, private val stillWithin: Float) {
    /** What the hand feels from a move: haptics follow it. */
    enum class Feel {
        NONE,
        /** It passed one of the dial's ticks ([TICK_STEPS]). */
        TICK,
        /** It reached an end. */
        STOP
    }

    init {
        require(turn in 0f..1f) { "a dial turns from 0 to 1, not $turn" }
    }

    /** Where the dial is turned, 0 to 1. */
    var turn: Float = turn
        private set

    /** The finger's last angle round the centre, in degrees, clockwise on screen; null before it's left the middle. */
    private var angle: Double? = null

    /** The finger is at [dx], [dy] from the dial's centre (screen pixels, y down): the touch, then each move. */
    fun move(dx: Float, dy: Float): Feel {
        if (hypot(dx, dy) < stillWithin) {
            angle = null
            return Feel.NONE
        }
        val now = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        val was = angle ?: now
        angle = now
        val round = ((now - was + 540.0) % 360.0) - 180.0
        val before = turn
        turn = (turn - (round / SWEEP_DEGREES).toFloat()).coerceIn(0f, 1f)
        return when {
            turn == before -> Feel.NONE
            turn == 0f || turn == 1f -> Feel.STOP
            tick(turn) != tick(before) -> Feel.TICK
            else -> Feel.NONE
        }
    }

    private fun tick(turn: Float): Int = (turn * LAST_POSITION).roundToInt() / TICK_STEPS

    companion object {
        /** How far a finger goes round for the whole turn, as far as a paddle's knob turns. */
        const val SWEEP_DEGREES = 300.0
        /** A paddle's positions, 0 to [LAST_POSITION], as an 8-bit machine reads its knob. */
        const val LAST_POSITION = 255
        /** Positions between ticks. */
        const val TICK_STEPS = 8
    }
}
