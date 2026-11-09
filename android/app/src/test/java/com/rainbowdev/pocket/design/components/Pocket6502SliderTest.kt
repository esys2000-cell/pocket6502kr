package com.rainbowdev.pocket.design.components

import org.junit.Assert.assertEquals
import org.junit.Test

class Pocket6502SliderTest {

    @Test
    fun `fraction is where the value sits in the range`() {
        assertEquals(0f, fractionOf(5f, 5f..50f), 0.0001f)
        assertEquals(1f, fractionOf(50f, 5f..50f), 0.0001f)
        assertEquals(0.2f, fractionOf(21f, 5f..85f), 0.0001f)
    }

    @Test
    fun `fraction stays on the track`() {
        assertEquals(0f, fractionOf(-10f, 0f..100f), 0.0001f)
        assertEquals(1f, fractionOf(150f, 0f..100f), 0.0001f)
    }

    @Test
    fun `a range with no span sits at the start`() {
        assertEquals(0f, fractionOf(3f, 3f..3f), 0.0001f)
    }

    @Test
    fun `a smooth slider has no step dots`() {
        assertEquals(emptyList<Float>(), tickFractions(0))
    }

    @Test
    fun `steps are the stops between the ends, plus both ends`() {
        assertEquals(listOf(0f, 0.25f, 0.5f, 0.75f, 1f), tickFractions(3))
    }
}
