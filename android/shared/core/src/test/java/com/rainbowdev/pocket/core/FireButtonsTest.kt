package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FireButtonsTest {
    private val three = FireButtons(listOf("B0", "B1", "B0+B1"))

    @Test
    fun eachIsNamedByItsIndex() {
        assertEquals("B0+B1", three.label(2))
        assertEquals("FIRE", FireButtons.FIRE.label(0))
        assertTrue(2 in three)
        assertFalse(1 in FireButtons.FIRE)
    }

    @Test(expected = IllegalStateException::class)
    fun aButtonItHasntGotHasNoName() {
        FireButtons.FIRE.label(1)
    }

    @Test
    fun theChoiceReadsAsASentence() {
        assertEquals("FIRE", FireButtons.FIRE.choices)
        assertEquals("A or B", FireButtons(listOf("A", "B")).choices)
        assertEquals("B0, B1, or B0+B1", three.choices)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aKeyboardHasAtLeastOne() {
        FireButtons(emptyList())
    }
}
