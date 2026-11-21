package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.ProgramStartOutcome
import com.rainbowdev.pocket.core.TextGrid
import org.junit.Assert.assertEquals
import org.junit.Test

/** A start's command, typed once the screen shows what it waits for ([StartTyping]). */
class StartTypingTest {
    private var now = 0L
    private val clock = RunningClock { now }
    private val keys = "RUN\n".toByteArray()

    private class Machine : StartTyping.Keyboard {
        var shown = ""
        val typed = mutableListOf<String>()
        var takes = true
        var remaining = -1
        override fun screen(): TextGrid = TextGrid(40, 2, 0, listOf("", shown))
        override fun type(keys: ByteArray): Int {
            if (!takes) return -1
            typed += String(keys)
            remaining = keys.size
            return keys.size
        }
        override fun remaining(): Int = remaining
    }

    private val machine = Machine()
    private val typing = StartTyping(TypedStart("READY", keys, giveUpAfterMs = 1_000), machine, clock)

    @Test
    fun itWaitsForTheTextThenTypesOnceAndEndsWhenTyped() {
        assertEquals(ProgramStartOutcome.Waiting, typing.outcome())
        assertEquals("nothing typed before READY", emptyList<String>(), machine.typed)
        machine.shown = "READY"
        assertEquals(ProgramStartOutcome.Waiting, typing.outcome())
        assertEquals(listOf("RUN\n"), machine.typed)
        assertEquals("still typing", ProgramStartOutcome.Waiting, typing.outcome())
        machine.remaining = -1
        assertEquals(ProgramStartOutcome.Ended(StartTyping.TYPED), typing.outcome())
        assertEquals("typed once", listOf("RUN\n"), machine.typed)
    }

    @Test
    fun theTextShowsInAnyCase() {
        machine.shown = "Ready"
        typing.outcome()
        assertEquals("a prompt in another case is the same prompt", listOf("RUN\n"), machine.typed)
    }

        @Test
    fun itGivesUpWhenTheTextNeverShows() {
        now = 1_001
        assertEquals(ProgramStartOutcome.Ended("\"READY\" never showed"), typing.outcome())
        machine.shown = "READY"
        typing.outcome()
        assertEquals("over: never typed later", emptyList<String>(), machine.typed)
    }

    @Test
    fun keysThatCantBeTypedEndIt() {
        machine.takes = false
        machine.shown = "READY"
        assertEquals(ProgramStartOutcome.Ended("the keys couldn't be typed"), typing.outcome())
    }
}
