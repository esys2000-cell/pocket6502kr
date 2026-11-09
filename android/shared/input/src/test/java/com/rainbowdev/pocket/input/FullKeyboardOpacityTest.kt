package com.rainbowdev.pocket.input

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Full keyboard's ◑ slider values. The old index is converted by settings step 1. */
class FullKeyboardOpacityTest {
    @Test
    fun valuesSnapToFivePercentSteps() {
        assertEquals(45, FullKeyboardOpacity.coerce(45))
        assertEquals(45, FullKeyboardOpacity.coerce(44))
        assertEquals(50, FullKeyboardOpacity.coerce(48))
    }

    @Test
    fun valuesStayWithinThirtyToHundred() {
        assertEquals(30, FullKeyboardOpacity.coerce(0))
        assertEquals(30, FullKeyboardOpacity.coerce(-20))
        assertEquals(100, FullKeyboardOpacity.coerce(250))
    }

    @Test
    fun sliderHasAStopEveryFivePercent() {
        // 30, 35, …, 100 is 15 stops: the two ends plus 13 in between.
        assertEquals(13, FullKeyboardOpacity.SLIDER_STEPS)
    }
}
