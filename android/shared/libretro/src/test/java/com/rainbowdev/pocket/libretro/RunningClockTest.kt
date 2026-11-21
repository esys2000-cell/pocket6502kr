package com.rainbowdev.pocket.libretro

import org.junit.Assert.assertEquals
import org.junit.Test

/** The time a machine has run ([RunningClock]): paused time doesn't count. */
class RunningClockTest {
    private var now = 1_000L
    private val clock = RunningClock { now }

    @Test
    fun itCountsFromItsStart() {
        now += 500
        clock.start()
        now += 300
        assertEquals(300, clock.elapsedMs())
    }

    @Test
    fun timePausedDoesntCount() {
        clock.start()
        now += 100
        clock.setPaused(true)
        now += 5_000
        assertEquals("not while paused", 100, clock.elapsedMs())
        clock.setPaused(true)
        now += 1_000
        clock.setPaused(false)
        now += 50
        assertEquals("a second pause changes nothing", 150, clock.elapsedMs())
    }

    @Test
    fun aStartForgetsAPause() {
        clock.setPaused(true)
        now += 1_000
        clock.start()
        now += 20
        assertEquals(20, clock.elapsedMs())
    }
}
