package com.rainbowdev.pocket.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TurboFireTest {
    private val ticker = ManualTicker()
    private val fired = mutableListOf<String>()
    private val turbo = TurboFire(ticker) { mask, source, down -> fired += "$source $mask ${if (down) "down" else "up"}" }

    @Test
    fun aHeldTurboButtonFiresAtItsRate() {
        turbo.press(1, "fire", Turbo(10))
        assertEquals("down at once", listOf("fire 1 down"), fired)
        ticker.advance(1_000)
        assertEquals("ten presses in a second: down, then up and down every 50 ms", 21, fired.size)
        assertEquals(listOf("fire 1 up", "fire 1 down"), fired.subList(1, 3))
    }

    @Test
    fun lettingGoPutsTheFireUpAndStopsIt() {
        turbo.press(1, "fire", Turbo(10))
        ticker.advance(20)
        assertTrue(turbo.release("fire"))
        assertEquals(listOf("fire 1 down", "fire 1 up"), fired)
        ticker.advance(1_000)
        assertEquals("nothing after", 2, fired.size)
        assertEquals(0, ticker.running)
    }

    @Test
    fun lettingGoBetweenPressesSendsNothingMore() {
        turbo.press(1, "fire", Turbo(10))
        ticker.advance(60)
        assertTrue(turbo.release("fire"))
        assertEquals("already up", listOf("fire 1 down", "fire 1 up"), fired)
    }

    @Test
    fun eachButtonPulsesAtItsOwnRate() {
        turbo.press(1, "slow", Turbo(5))
        turbo.press(2, "fast", Turbo(10))
        ticker.advance(100)
        assertEquals(
            listOf("slow 1 down", "fast 2 down", "fast 2 up", "slow 1 up", "fast 2 down"),
            fired
        )
    }

    @Test
    fun aPlainButtonIsntTurbos() {
        assertFalse(turbo.release("plain"))
        assertTrue(fired.isEmpty())
    }

    @Test
    fun stoppingAllLeavesTheFireToTheCaller() {
        turbo.press(1, "fire", Turbo(10))
        turbo.stopAll()
        ticker.advance(1_000)
        assertEquals(listOf("fire 1 down"), fired)
        assertFalse("forgotten", turbo.release("fire"))
    }

    @Test
    fun theRateIsFiveToFifteenPressesASecond() {
        assertEquals(emptyList<String>(), Turbo(5).rangeProblems("Fire button"))
        assertEquals(emptyList<String>(), Turbo(15).rangeProblems("Fire button"))
        assertEquals(listOf("Fire button turbo must be between 5 and 15 presses a second"), Turbo(16).rangeProblems("Fire button"))
        assertEquals(1, Turbo(4).rangeProblems("Fire button").size)
    }
}
