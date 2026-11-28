package com.rainbowdev.pocket.design.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusLandingsTest {
    private val landings = FocusLandings()

    @Test
    fun aLandingAskedForIsUnderWayUntilItsTakenToRun() {
        assertFalse(landings.underWay)
        landings.land { }
        assertTrue("asked for: the net waits", landings.underWay)
        assertEquals(1, landings.take().size)
        assertFalse("taken and not running", landings.underWay)
    }

    @Test
    fun whileTheyRunTheyreStillUnderWay() {
        landings.land { }
        landings.take()
        landings.running = true
        assertTrue("the net waits for a landing running (a scroll, a folder listing)", landings.underWay)
    }

    @Test
    fun eachLandingAskedForWakesTheRunnerAndTheyRunInOrder() {
        val ran = mutableListOf<Int>()
        landings.land { ran += 1 }
        landings.land { ran += 2 }
        assertEquals("the runner wakes on each", 2, landings.asked)
        kotlinx.coroutines.runBlocking { landings.take().forEach { it() } }
        assertEquals(listOf(1, 2), ran)
    }
}
