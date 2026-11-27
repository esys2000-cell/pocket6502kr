package com.rainbowdev.pocket.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class MachineControllerTest {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "EmulatorControl") }
    private val engine = FakeEngine()
    private val machine = MachineController(engine, executor.asCoroutineDispatcher())

    @After
    fun tearDown() = executor.shutdown()

    private fun withD1(hd: String? = null, model: OrbModel = OrbModel.MARK_I, protectedSlots: List<MediaSlot> = emptyList()) =
        engineStart(model, media = mapOf(D1 to "d1.dsk") + listOfNotNull(hd?.let { HD to it }), protectedSlots = protectedSlots)

    @Test
    fun startAppliesSettingsThenRunsOnTheControlThread() = runBlocking {
        val result = machine.start(withD1())
        assertTrue(result is StartResult.Started)
        assertTrue(machine.alive)
        assertEquals(listOf("init", "video", "speed", "speaker", "soundCard", "muted", "caps=true", "paused=false", "run", "paused=false"),
            engine.calls)
        // The pause applied after start-up may come from any thread; the rest are on the control thread.
        assertTrue("${engine.calls} ${engine.threads}", engine.threads.dropLast(1).all { it.startsWith("EmulatorControl") })
    }

    @Test
    fun aFailedStartLeavesNoMachineAndGivesTheReason() = runBlocking {
        val missing = StartProblem.MissingRom(listOf("mark3.rom"))
        engine.initResult = EngineStartResult.NotStarted(missing)
        val result = machine.start(withD1())
        assertEquals(StartResult.NotStarted(missing), result)
        assertFalse(machine.alive)
        assertEquals(listOf("init"), engine.calls)
    }

    @Test
    fun startingAgainStopsTheOldMachineFirst() = runBlocking {
        machine.start(withD1())
        engine.calls.clear()
        machine.start(withD1())
        assertEquals("stop", engine.calls.first())
        assertEquals(1, engine.calls.count { it == "init" })
    }

    @Test
    fun stopOnlyCallsNativeWhenSomethingRuns() = runBlocking {
        machine.stop()
        assertTrue(engine.calls.isEmpty())
        machine.start(withD1())
        machine.stop()
        assertFalse(machine.alive)
        assertEquals("stop", engine.calls.last())
    }

    @Test
    fun aMachineStartsPausedWhenAMenuIsAlreadyOpen() = runBlocking {
        machine.setPaused(PauseReason.MENU, true)
        // Nothing runs yet: no native call.
        assertTrue(engine.calls.isEmpty())
        machine.start(withD1())
        assertTrue(engine.calls.indexOf("paused=true") < engine.calls.indexOf("run"))
        assertEquals(true, engine.paused)
        assertFalse(machine.acceptsGameKeys())
    }

    @Test
    fun itRunsOnlyWhenEveryReasonIsGone() = runBlocking {
        machine.start(withD1())
        machine.setPaused(PauseReason.UI, true)
        machine.setPaused(PauseReason.BACKGROUND, true)
        machine.setPaused(PauseReason.UI, false)
        assertEquals(true, engine.paused)
        machine.setPaused(PauseReason.BACKGROUND, false)
        assertEquals(false, engine.paused)
        assertTrue(machine.acceptsGameKeys())
    }

    @Test
    fun aHoldKeepsItPausedEvenWithNoReason() = runBlocking {
        machine.start(withD1())
        machine.holdingPause {
            assertEquals(true, engine.paused)
            assertTrue(machine.pauseWanted())
        }
        assertEquals(false, engine.paused)
        // Hold now, let go later (going to the background).
        machine.hold()
        assertTrue(machine.pauseWanted())
        machine.release()
        assertFalse(machine.pauseWanted())
    }

    @Test
    fun anExtraReleaseDoesNotCancelTheNextHold() = runBlocking {
        machine.start(withD1())
        machine.hold()
        machine.release()
        machine.release() // one too many: ignored
        assertFalse(machine.pauseWanted())
        machine.hold()
        assertTrue(machine.pauseWanted())
        assertEquals(true, engine.paused)
        machine.release()
        assertEquals(false, engine.paused)
    }

    @Test
    fun anUnpauseThatOvertakesAPauseStillWins() = runBlocking {
        machine.start(withD1())
        // Thread A pauses, and stops inside the native call...
        val gate = java.util.concurrent.CountDownLatch(1)
        engine.pauseGate = gate
        val a = Thread { machine.setPaused(PauseReason.UI, true) }.apply { start() }
        assertTrue(engine.atPauseGate.await(5, java.util.concurrent.TimeUnit.SECONDS))
        // ...while thread B unpauses. B must not get its native call in first.
        val b = Thread { machine.setPaused(PauseReason.UI, false) }.apply { start() }
        Thread.sleep(100)
        gate.countDown()
        a.join(5_000)
        b.join(5_000)
        assertFalse(machine.pauseWanted())
        assertEquals("the machine was left paused with no reason: ${engine.calls}", false, engine.paused)
    }

    @Test
    fun keysGoToTheGameInTheBackgroundButNotUnderAMenu() = runBlocking {
        assertFalse(machine.acceptsGameKeys())     // nothing runs
        machine.start(withD1())
        machine.setPaused(PauseReason.BACKGROUND, true)
        assertTrue(machine.acceptsGameKeys())
        machine.setPaused(PauseReason.UI, true)
        assertFalse(machine.acceptsGameKeys())
    }

    @Test
    fun exclusiveOperationsNeverOverlap() = runBlocking {
        val order = mutableListOf<String>()
        val first = async {
            machine.exclusive { order += "a start"; delay(50); order += "a end" }
        }
        delay(10)
        val second = async { machine.exclusive { order += "b start"; order += "b end" } }
        first.await(); second.await()
        assertEquals(listOf("a start", "a end", "b start", "b end"), order)
    }

    // --- What RESET does ---

    @Test
    fun resetWithNothingRunningBoots() {
        assertEquals(ResetAction.COLD_BOOT, machine.resetAction(running = false, withMedia = emptySet()))
        assertEquals(ResetAction.COLD_BOOT, machine.resetAction(running = false, withMedia = setOf(D1, HD)))
    }

    @Test
    fun resetOfAFloppyGameIsAWarmReset() = runBlocking {
        machine.start(withD1())
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, withMedia = setOf(D1)))
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, withMedia = setOf(D1, D2)))
    }

    @Test
    fun resetWithNewStartOnlyMediaRestarts() = runBlocking {
        machine.start(withD1())
        assertEquals(ResetAction.RESTART, machine.resetAction(running = true, withMedia = setOf(D1, HD)))
    }

    @Test
    fun aHardDiskTheMachineStartedWithNeedsNoRestart() = runBlocking {
        machine.start(withD1(hd = "total replay.hdv"))
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, withMedia = setOf(D1, HD)))
        machine.start(withD1())
        assertEquals(ResetAction.RESTART, machine.resetAction(running = true, withMedia = setOf(D1, HD)))
    }

    /** Two engines, as a family can have: the Grand's reset doesn't start the disks (like KEGS's). */
    private val mark = FakeEngine()
    private val grand = FakeEngine(resetStartsMedia = false)
    private val switched = MachineController(
        EngineSwitch({ if (it == OrbModel.GRAND) grand else mark }, first = mark),
        executor.asCoroutineDispatcher()
    )

    /** The Grand's reset doesn't start the disks: restart instead. */
    @Test
    fun resetOfAGrandRestarts() = runBlocking {
        switched.start(withD1(model = OrbModel.GRAND))
        assertFalse(switched.resetStartsDisks)
        assertEquals(ResetAction.RESTART, switched.resetAction(running = true, withMedia = setOf(D1)))
        switched.start(withD1())
        assertTrue(switched.resetStartsDisks)
        assertEquals(ResetAction.WARM_RESET, switched.resetAction(running = true, withMedia = setOf(D1)))
    }

    @Test
    fun aModelsPictureSaysHowItsEngineDrawsItsLinesRunningOrNot() {
        mark.lines = FrameLines.PICTURE_THEN_GAP
        assertEquals("the Mark's engine, nothing started", FrameLines.PICTURE_THEN_GAP, switched.pictureShape(OrbModel.MARK_III, showBorder = true).lines)
        assertEquals("the Grand's engine", FrameLines.PLAIN, switched.pictureShape(OrbModel.GRAND, showBorder = true).lines)
    }

    @Test
    fun theSwitchStartsTheModelsEngineAndStopsTheOtherFirst() = runBlocking {
        switched.start(withD1(model = OrbModel.GRAND))
        assertEquals(listOf("init"), grand.calls.take(1))
        assertTrue(mark.calls.toString(), "init" !in mark.calls)
        switched.start(withD1())
        assertTrue("the Grand stopped before the Mark I started", "stop" in grand.calls)
        assertEquals("init", mark.calls.first { it != "stop" })
    }

    @Test
    fun aSaveStateLoadsBeforeTheFirstFrame() = runBlocking {
        val result = machine.start(withD1()) { listOf(loadState("x.yaml").let { "loaded $it" }) }
        assertEquals(StartResult.Started(listOf("loaded Done")), result)
        assertTrue(engine.calls.indexOf("loadState") < engine.calls.indexOf("run"))
    }

    /** Loading a state puts the disks in again, taking WRITE PROTECT from the file. */
    @Test
    fun writeProtectIsSetAfterASaveStateLoads() = runBlocking {
        machine.start(withD1(protectedSlots = listOf(OrbSlots.D2))) { loadState("x.yaml"); emptyList() }
        val protect = engine.calls.indexOf("protect 2 true")
        assertTrue(engine.calls.toString(), engine.calls.indexOf("loadState") < protect && protect < engine.calls.indexOf("run"))
        assertTrue("D1 left alone", "protect 1 true" !in engine.calls)
    }

    @Test
    fun abandonStopsCallsFromTheUi() = runBlocking {
        machine.start(withD1())
        machine.abandon {}
        assertFalse(machine.alive)
        assertEquals(null, machine.ifAlive { reset() })
    }

    @Test
    fun abandonStopsTheMachineBehindAStartInFlightThenRunsWhatComesAfter() = runBlocking {
        machine.start(withD1())
        val inFlight = CountDownLatch(1)
        executor.execute { inFlight.await() }
        var callsAfterStop: List<String>? = null
        var afterStopThread: String? = null
        machine.abandon {
            callsAfterStop = engine.calls.toList()
            afterStopThread = Thread.currentThread().name
        }
        assertEquals("nothing stops while a start is still in flight", null, callsAfterStop)
        inFlight.countDown()
        executor.submit {}.get()
        assertEquals("stopped, then what comes after", "stop", callsAfterStop?.last())
        assertEquals("on the control thread", "EmulatorControl", afterStopThread)
    }

    @Test
    fun abandonStopsEvenWithNoMachineMarkedRunning() {
        machine.abandon {}
        executor.submit {}.get()
        assertEquals("a cancelled start may have made one", listOf("stop"), engine.calls)
    }
}
