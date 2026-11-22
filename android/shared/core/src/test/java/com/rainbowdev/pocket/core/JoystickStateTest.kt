package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A digital joystick's state: directions and fire held together. */
class JoystickStateTest {
    @Test
    fun aDiagonalWithFireHoldsAllThree() {
        val held = JoystickState.UP + JoystickState.LEFT + JoystickState.FIRE
        assertTrue(held.isHeld(JoystickState.UP))
        assertTrue(held.isHeld(JoystickState.LEFT))
        assertTrue(held.isHeld(JoystickState.FIRE))
        assertTrue(held.isHeld(JoystickState.UP + JoystickState.LEFT))
        assertFalse(held.isHeld(JoystickState.DOWN))
        assertFalse(held.isHeld(JoystickState.RIGHT))
    }

    @Test
    fun isHeldNeedsEverythingAskedAbout() {
        assertFalse(JoystickState.UP.isHeld(JoystickState.UP + JoystickState.FIRE))
    }

    @Test
    fun eachDirectionAndFireIsItsOwnBit() {
        val each = listOf(JoystickState.UP, JoystickState.DOWN, JoystickState.LEFT, JoystickState.RIGHT, JoystickState.FIRE)
        assertEquals(31, each.fold(JoystickState.NONE, JoystickState::plus).mask)
        assertTrue(each.none { it.mask and (it.mask - 1) != 0 })
    }

    private fun at(degrees: Double, held: JoystickState = JoystickState.NONE) = Math.toRadians(degrees).let {
        JoystickState.ofAxes(kotlin.math.cos(it).toFloat(), kotlin.math.sin(it).toFloat(), held)
    }

    @Test
    fun aStickIsEightWaysWithWideStraightOnesAndNarrowDiagonals() {
        assertEquals(JoystickState.RIGHT, at(0.0))
        assertEquals("30° off straight is still straight", JoystickState.RIGHT, at(29.0))
        assertEquals(JoystickState.DOWN + JoystickState.RIGHT, at(31.0))
        assertEquals(JoystickState.DOWN, at(90.0))
        assertEquals(JoystickState.DOWN + JoystickState.LEFT, at(135.0))
        assertEquals(JoystickState.LEFT, at(180.0))
        assertEquals(JoystickState.UP + JoystickState.LEFT, at(225.0))
        assertEquals(JoystickState.UP, at(270.0))
        assertEquals("y is down the screen: up and right", JoystickState.UP + JoystickState.RIGHT, at(315.0))
        assertEquals(JoystickState.RIGHT, at(331.0))
    }

    @Test
    fun aThumbDriftingUpWhileWalkingRightDoesntJump() {
        val walking = at(0.0)
        assertEquals("25° up: still walking", JoystickState.RIGHT, at(-25.0, walking))
        assertEquals("35° up, past the edge but within the stay: still walking", JoystickState.RIGHT, at(-35.0, walking))
        assertEquals("45° up, the diagonal itself: jumping", JoystickState.UP + JoystickState.RIGHT, at(-45.0, walking))
    }

    @Test
    fun aHeldDiagonalStaysPastItsEdgeToo() {
        val jumping = JoystickState.UP + JoystickState.RIGHT
        assertEquals(jumping, at(-25.0, jumping))
        assertEquals("well into right's slice", JoystickState.RIGHT, at(-5.0, jumping))
    }

    @Test
    fun fireHeldWithTheDirectionsDoesntChangeTheStay() {
        assertEquals(JoystickState.RIGHT, at(-35.0, JoystickState.RIGHT + JoystickState.FIRE))
    }

    @Test
    fun eachOfTheEightWaysPointsWhereItsSliceIsMiddled() {
        JoystickState.EIGHT_WAYS.forEach { way ->
            assertEquals("pushed straight at it, a stick holds it", way, at(requireNotNull(JoystickState.degreesOf(way))))
        }
        assertEquals("up and right, y down", 315.0, JoystickState.degreesOf(JoystickState.UP + JoystickState.RIGHT)!!, 0.0)
        assertEquals("fire is no direction", null, JoystickState.degreesOf(JoystickState.FIRE))
    }

    @Test
    fun theEightSlicesGoRoundTheCircleEdgeToEdgeAsTheStickHoldsThem() {
        val slices = JoystickState.EIGHT_WAYS.map { requireNotNull(JoystickState.sliceOf(it)) }
        slices.zipWithNext().forEach { (one, next) -> assertEquals("each slice starts where the last ends", one.endInclusive, next.start, 1e-9) }
        assertEquals("all the way round", slices.first().start + 360.0, slices.last().endInclusive, 1e-9)
        JoystickState.EIGHT_WAYS.zip(slices).forEach { (way, slice) ->
            assertEquals("just inside its slice, a stick holds it", way, at(slice.start + 0.5))
            assertEquals(way, at(slice.endInclusive - 0.5))
        }
        assertEquals("right takes up, down, left and right's 60°", -30.0..30.0, JoystickState.sliceOf(JoystickState.RIGHT))
        assertEquals("fire is no direction", null, JoystickState.sliceOf(JoystickState.FIRE))
    }

    @Test
    fun aCentredStickHoldsNothing() {
        assertEquals(JoystickState.NONE, JoystickState.ofAxes(0f, 0f, JoystickState.RIGHT))
    }
}
