package com.rainbowdev.pocket.design.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DrumRestTest {

    @Test
    fun restingWhereItStartedIsNoChoice() {
        assertEquals(false, DrumRest(0).cameToRest(0))
    }

    @Test
    fun aTurnAwayAndStraightBackIsTwoChoices() {
        // SYS → 130XE → SYS, faster than the page can show 130XE: going back
        // to SYS must still be a choice, or 130XE stays kept under a drum showing SYS.
        val rest = DrumRest(0)
        assertEquals("away: a choice", true, rest.cameToRest(2))
        assertEquals("back where it started: a choice too", true, rest.cameToRest(0))
    }

    @Test
    fun restingAgainOnTheSameStopIsNoNewChoice() {
        val rest = DrumRest(0)
        rest.cameToRest(1)
        assertEquals(false, rest.cameToRest(1))
    }
}
