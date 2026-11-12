package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FireButtonsTest {
    private val three = FireButtons(
        listOf(FireButton("B0", held = 0b01), FireButton("B1", held = 0b10), FireButton("B0+B1", held = 0b11))
    )

    @Test
    fun eachIsNamedByItsIndex() {
        assertEquals("B0+B1", three.label(2))
        assertEquals("FIRE", FireButtons.FIRE.label(0))
        assertTrue(2 in three)
        assertFalse(1 in FireButtons.FIRE)
    }

    @Test
    fun eachHoldsTheMachinesButtonsItSays() {
        assertEquals(listOf(0b01, 0b10, 0b11), three.buttons.map { it.held })
        assertEquals(0b1, FireButtons.FIRE[0].held)
    }

    @Test(expected = IllegalStateException::class)
    fun aButtonItHasntGotHasNoName() {
        FireButtons.FIRE.label(1)
    }

    @Test
    fun theChoiceReadsAsASentence() {
        assertEquals("FIRE", FireButtons.FIRE.choices)
        assertEquals("A or B", FireButtons(listOf(FireButton("A", 0b01), FireButton("B", 0b10))).choices)
        assertEquals("B0, B1, or B0+B1", three.choices)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aKeyboardHasAtLeastOne() {
        FireButtons(emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun aFireButtonHoldsSomething() {
        FireButton("NONE", held = 0)
    }
}
