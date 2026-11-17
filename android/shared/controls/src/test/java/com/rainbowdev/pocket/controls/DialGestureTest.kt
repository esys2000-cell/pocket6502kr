package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.controls.DialGesture.Feel
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class DialGestureTest {
    /** A dial from [turn], its finger [RADIUS] from the centre at [degrees] (clockwise on screen from the right). */
    private fun dial(turn: Float = 0.5f) = DialGesture(turn, stillWithin = STILL)

    private fun DialGesture.at(degrees: Double, radius: Double = RADIUS): Feel {
        val rad = Math.toRadians(degrees)
        return move((radius * cos(rad)).toFloat(), (radius * sin(rad)).toFloat())
    }

    /** The finger goes round from [from] to [to] degrees in one-degree moves; what it felt. */
    private fun DialGesture.round(from: Int, to: Int): List<Feel> {
        val degrees = if (to >= from) from..to else from downTo to
        return degrees.map { at(it.toDouble()) }.filter { it != Feel.NONE }
    }

    @Test
    fun touchingDoesntTurnIt() {
        val dial = dial()
        assertEquals(Feel.NONE, dial.at(123.0))
        assertEquals(0.5f, dial.turn)
    }

    @Test
    fun clockwiseLowersItByAsMuchAsTheFingerGoesRound() {
        val dial = dial()
        dial.at(0.0)
        dial.at(90.0)
        assertEquals(0.5f - 90f / 300f, dial.turn, 1e-5f)
        dial.at(30.0)
        assertEquals("anticlockwise raises it", 0.5f - 30f / 300f, dial.turn, 1e-5f)
    }

    @Test
    fun threeHundredDegreesIsTheWholeWay() {
        val dial = dial(turn = 1f)
        dial.round(0, 300)
        assertEquals(0f, dial.turn, 1e-5f)
    }

    @Test
    fun goingPastTheLeftEdgeOfTheCircleDoesntJump() {
        val dial = dial()
        dial.at(179.0)
        dial.at(-179.0)
        assertEquals("2 degrees clockwise", 0.5f - 2f / 300f, dial.turn, 1e-5f)
    }

    @Test
    fun itStopsAtEachEndAndComesBackAtOnce() {
        val dial = dial(turn = 0.1f)
        val felt = dial.round(0, 60)
        assertEquals(Feel.STOP, felt.last())
        assertEquals(1, felt.count { it == Feel.STOP })
        assertEquals(0f, dial.turn)
        assertEquals("on past the end: still there, nothing felt", emptyList<Feel>(), dial.round(60, 120))
        dial.at(119.0)
        assertEquals("back a degree turns it at once", 1f / 300f, dial.turn, 1e-5f)
        dial.round(119, -300)
        assertEquals("and up to the other end", 1f, dial.turn)
    }

    @Test
    fun itTicksEveryEightPositions() {
        val dial = dial(turn = 0f)
        dial.at(0.0)
        val felt = dial.round(0, -151)
        // Just past half the way: positions 0 to 128, a tick at each multiple of 8 after 0.
        assertEquals(151f / 300f, dial.turn, 1e-4f)
        assertEquals(List(16) { Feel.TICK }, felt)
    }

    @Test
    fun theMiddleTurnsNothingAndLeavingItDoesntJump() {
        val dial = dial()
        dial.at(0.0)
        dial.at(10.0, radius = STILL / 2.0)
        dial.at(180.0)
        assertEquals("across the centre: no half turn", 0.5f, dial.turn)
        dial.at(170.0)
        assertEquals(0.5f + 10f / 300f, dial.turn, 1e-5f)
    }

    private companion object {
        const val RADIUS = 100.0
        const val STILL = 20f
    }
}
