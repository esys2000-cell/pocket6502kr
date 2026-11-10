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
}
