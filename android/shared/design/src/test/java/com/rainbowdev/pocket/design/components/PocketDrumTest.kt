package com.rainbowdev.pocket.design.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PocketDrumTest {

    @Test
    fun theStopInTheWindowIsTheNearestOne() {
        assertEquals("unturned, the first", 0, centredStop(0f, 100f, 4))
        assertEquals("just under half a stop on, still the first", 0, centredStop(49f, 100f, 4))
        assertEquals("past half a stop, the next", 1, centredStop(51f, 100f, 4))
        assertEquals("exactly on the third", 2, centredStop(200f, 100f, 4))
    }

    @Test
    fun aDrumTurnedPastItsEndsShowsItsEndStops() {
        assertEquals("overscrolled up: the first", 0, centredStop(-80f, 100f, 4))
        assertEquals("overscrolled down: the last", 3, centredStop(900f, 100f, 4))
    }

    @Test
    fun anEmptyDrumHasNoStopToShowButDoesntFail() {
        assertEquals(0, centredStop(120f, 100f, 0))
    }

    @Test
    fun aStopsDistanceFromTheWindowIsSignedInStops() {
        assertEquals("the one resting there", 0f, stopsFromWindow(2, 200f, 100f), 0.0001f)
        assertEquals("one above", -1f, stopsFromWindow(1, 200f, 100f), 0.0001f)
        assertEquals("half way to the next", 0.5f, stopsFromWindow(3, 250f, 100f), 0.0001f)
    }

    @Test
    fun theFaceInTheWindowShowsWholeAndTheOthersSquashedByTheCurve() {
        assertEquals("in the window", 1f, faceOf(0f), 0.0001f)
        val next = faceOf(1f)
        val afterThat = faceOf(2f)
        assertTrue("a neighbour shows squashed ($next)", next in 0.6f..0.75f)
        assertEquals("two away is round the back", 0f, afterThat, 0.0001f)
        assertEquals("above and below alike", faceOf(-1f), next, 0.0001f)
    }

    @Test
    fun aStopInTheWindowStaysPutAndTheOthersCloseInAsTheDrumCurves() {
        assertEquals("the window's stop", 0f, roundShift(0f, 100f), 0.0001f)
        val below = roundShift(1f, 100f)
        assertTrue("the stop below moves up towards the window ($below)", below < -5f && below > -20f)
        assertEquals("above and below alike", -below, roundShift(-1f, 100f), 0.0001f)
    }

    @Test
    fun aStopPastAQuarterTurnStaysAtTheDrumsEdge() {
        val edge = 100f / STOP_ANGLE.toFloat()
        assertEquals(edge, 3f * 100f + roundShift(3f, 100f), 0.01f)
    }

    @Test
    fun aFacePastAQuarterTurnDoesntShow() {
        assertEquals(0f, faceOf(4f), 0.0001f)
    }
}
