package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** START A PROGRAM's watch: the notice, then the outcome in the log; the tape deck watched with the lights; a machine that stopped by itself. */
class MachinePollsTest {
    private val target = OrbStart("Hello")

    private class Log : AppLog {
        val lines = mutableListOf<String>()
        override fun info(message: String) { lines += message }
        override fun warn(message: String, error: Throwable?) { lines += message }
    }

    private fun watch(engine: FakeEngine, log: Log, notices: MutableList<String>) = runBlocking {
        val polls = MachinePolls(engine, this, { true }, {}, {}, {}, { notices += it }, log)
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

    @Test
    fun theTapeDeckIsShownWhenItChangesAndNoneOnceStopped() = runBlocking {
        val engine = FakeEngine()
        val shown = mutableListOf<TapeDeckShown?>()
        var polls = 0
        val watcher = MachinePolls(engine, this, { polls++ < 3 }, {}, {}, { shown += it }, {}, Log())
        engine.deck = TapeDeckNow(TapeMotion.PLAYING, 7)
        watcher.startWatching()
        kotlinx.coroutines.yield()
        while (polls < 4) kotlinx.coroutines.delay(10)
        watcher.stop()
        assertEquals(
            "once while it stays the same, then none",
            listOf(TapeDeckShown(OrbSlots.TAPE.id, TapeDeckNow(TapeMotion.PLAYING, 7)), null),
            shown
        )
    }

    @Test
    fun aMachineThatStoppedByItselfIsReportedOnceAndNoLongerWatched() = runBlocking {
        val engine = FakeEngine()
        var polls = 0
        val watcher = MachinePolls(engine, this, { polls++; true }, {}, {}, {}, {}, Log())
        val reported = async(start = CoroutineStart.UNDISPATCHED) { watcher.stoppedByItself.first() }
        watcher.startWatching()
        while (polls < 2) delay(10)
        engine.stoppedByItself = true
        withTimeout(2_000) { reported.await() }
        val pollsWhenReported = polls
        delay(600)
        assertEquals("the watching ends with the report: nothing is left to ask", pollsWhenReported, polls)
    }
}
