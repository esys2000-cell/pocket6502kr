package com.rainbowdev.pocket.core

import com.pocket6502.core.AppleStart
import com.pocket6502.core.AutoStart
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** START A PROGRAM's watch: the notice, then the outcome in the log. */
class MachinePollsTest {
    private val target = AppleStart.Requested(AutoStart.Target("HELLO", 'B', "Hello"))

    private class Log : AppLog {
        val lines = mutableListOf<String>()
        override fun info(message: String) { lines += message }
        override fun warn(message: String, error: Throwable?) { lines += message }
    }

    private fun watch(engine: FakeEngine, log: Log, notices: MutableList<String>) = runBlocking {
        val polls = MachinePolls(engine, this, { true }, {}, { notices += it }, log)
        polls.watchProgramStart(target)
    }

    @Test
    fun itPollsUntilTheProgramStartEndsAndLogsHow() {
        val engine = FakeEngine()
        engine.programStartOutcomes += listOf(ProgramStartOutcome.Waiting, ProgramStartOutcome.Ended("STARTED"))
        val log = Log()
        val notices = mutableListOf<String>()
        watch(engine, log, notices)
        assertEquals(listOf("Starting Hello… (best effort)"), notices)
        assertEquals(2, engine.programStartPolls)
        assertEquals(listOf("start a program $target: STARTED"), log.lines)
    }

    @Test
    fun aMachineWithoutStartAProgramIsntPolled() {
        val engine = FakeEngine(startsPrograms = false)
        val log = Log()
        watch(engine, log, mutableListOf())
        assertEquals(0, engine.programStartPolls)
        assertEquals(listOf("start a program $target: this machine has no START A PROGRAM"), log.lines)
    }
}
