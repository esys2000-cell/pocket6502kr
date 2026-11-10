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

    @Test
    fun aStickIsEightWaysInSlicesCentredOnEachDirection() {
        fun at(degrees: Double) = Math.toRadians(degrees).let { JoystickState.ofAxes(kotlin.math.cos(it).toFloat(), kotlin.math.sin(it).toFloat()) }
        assertEquals(JoystickState.RIGHT, at(0.0))
        assertEquals(JoystickState.RIGHT, at(22.0))
        assertEquals(JoystickState.DOWN + JoystickState.RIGHT, at(23.0))
        assertEquals(JoystickState.DOWN, at(90.0))
        assertEquals(JoystickState.DOWN + JoystickState.LEFT, at(135.0))
        assertEquals(JoystickState.LEFT, at(180.0))
        assertEquals(JoystickState.UP + JoystickState.LEFT, at(225.0))
        assertEquals(JoystickState.UP, at(270.0))
        assertEquals(JoystickState.UP + JoystickState.RIGHT, at(315.0))
        assertEquals(JoystickState.RIGHT, at(338.0))
    }

    @Test
    fun aCentredStickHoldsNothing() {
        assertEquals(JoystickState.NONE, JoystickState.ofAxes(0f, 0f))
    }

    @Test
    fun theStickDrivesThePortPickedIfItsOneElseTheDefault() {
        val ports = JoystickPorts(count = 2, default = 1)
        assertEquals(1, ports.inUse(null))
        assertEquals(0, ports.inUse(0))
        assertEquals(1, ports.inUse(5))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aDefaultPortIsOneOfThePorts() {
        JoystickPorts(count = 2, default = 2)
    }

    @Test(expected = IllegalArgumentException::class)
    fun oneJoystickPortIsNoChoice() {
        JoystickPorts(count = 1, default = 0)
    }
}
