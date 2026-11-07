package com.pocket6502.core

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors

class MachineControllerTest {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "EmulatorControl") }
    private val engine = FakeEngine()
    private val machine = MachineController(engine, executor.asCoroutineDispatcher())

    @After
    fun tearDown() = executor.shutdown()

    private fun config(hd: String? = null, model: AppleModel = AppleModel.II) = MachineConfig(
        media = mapOf(D1 to "d1.dsk") + listOfNotNull(hd?.let { HD to it }), model = model, romDirectory = null,
        videoModeIndex = 0, speedPercent = 100, speakerVolumePercent = 50,
        mockingboardVolumePercent = 50, audioMuted = false
    )

    @Test
    fun startAppliesSettingsThenRunsOnTheControlThread() = runBlocking {
        val result = machine.start(config())
        assertTrue(result is StartResult.Started)
        assertTrue(machine.alive)
        assertEquals(listOf("init", "video", "speed", "speaker", "mockingboard", "muted", "caps=true", "paused=false", "run", "paused=false"),
            engine.calls)
        // The pause applied after start-up may come from any thread; the rest are on the control thread.
        assertTrue("${engine.calls} ${engine.threads}", engine.threads.dropLast(1).all { it.startsWith("EmulatorControl") })
    }

    @Test
    fun aFailedStartLeavesNoMachineAndGivesTheReason() = runBlocking {
        engine.initResult = -1
        engine.errorText = "Missing required user-supplied ROM: Apple2e.rom"
        val result = machine.start(config())
        assertEquals(StartResult.Failed("Missing required user-supplied ROM: Apple2e.rom"), result)
        assertFalse(machine.alive)
        assertEquals(listOf("init"), engine.calls)
    }

    @Test
    fun startingAgainStopsTheOldMachineFirst() = runBlocking {
        machine.start(config())
        engine.calls.clear()
        machine.start(config())
        assertEquals("stop", engine.calls.first())
        assertEquals(1, engine.calls.count { it == "init" })
    }

    @Test
    fun stopOnlyCallsNativeWhenSomethingRuns() = runBlocking {
        machine.stop()
        assertTrue(engine.calls.isEmpty())
        machine.start(config())
        machine.stop()
        assertFalse(machine.alive)
        assertEquals("stop", engine.calls.last())
    }

    @Test
    fun aMachineStartsPausedWhenAMenuIsAlreadyOpen() = runBlocking {
        machine.setPaused(PauseReason.MENU, true)
        // Nothing runs yet: no native call.
        assertTrue(engine.calls.isEmpty())
        machine.start(config())
        assertTrue(engine.calls.indexOf("paused=true") < engine.calls.indexOf("run"))
        assertEquals(true, engine.paused)
        assertFalse(machine.acceptsGameKeys())
    }

    @Test
    fun itRunsOnlyWhenEveryReasonIsGone() = runBlocking {
        machine.start(config())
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
        machine.start(config())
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
        machine.start(config())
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
        machine.start(config())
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
        machine.start(config())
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
        assertEquals(ResetAction.COLD_BOOT, machine.resetAction(running = false, newStartOnlyMedia = false))
        assertEquals(ResetAction.COLD_BOOT, machine.resetAction(running = false, newStartOnlyMedia = true))
    }

    @Test
    fun resetOfAFloppyGameIsAWarmReset() = runBlocking {
        machine.start(config())
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, newStartOnlyMedia = false))
    }

    @Test
    fun resetWithNewStartOnlyMediaRestarts() = runBlocking {
        machine.start(config())
        assertEquals(ResetAction.RESTART, machine.resetAction(running = true, newStartOnlyMedia = true))
    }

    @Test
    fun theMachineKeepsTheSlotsItStartedWith() = runBlocking {
        machine.start(config(hd = "total replay.hdv"))
        assertEquals(setOf(D1, HD), machine.startedWith)
        machine.start(config())
        assertEquals(setOf(D1), machine.startedWith)
    }

    /** Two engines as the Apple has them: one for the IIgs whose reset doesn't start the disks, like KEGS. */
    private val appleII = FakeEngine()
    private val iigs = FakeEngine(resetStartsMedia = false)
    private val switched = MachineController(
        EngineSwitch({ if (it == AppleModel.IIGS) iigs else appleII }, first = appleII),
        executor.asCoroutineDispatcher()
    )

    /** KEGS's reset is the IIgs's Ctrl-Reset, which doesn't start the disks: restart instead. */
    @Test
    fun resetOfAIigsRestarts() = runBlocking {
        switched.start(config(model = AppleModel.IIGS))
        assertFalse(switched.resetStartsDisks)
        assertEquals(ResetAction.RESTART, switched.resetAction(running = true, newStartOnlyMedia = false))
        switched.start(config())
        assertTrue(switched.resetStartsDisks)
        assertEquals(ResetAction.WARM_RESET, switched.resetAction(running = true, newStartOnlyMedia = false))
    }

    @Test
    fun theSwitchStartsTheModelsEngineAndStopsTheOtherFirst() = runBlocking {
        switched.start(config(model = AppleModel.IIGS))
        assertEquals(listOf("init"), iigs.calls.take(1))
        assertTrue(appleII.calls.toString(), "init" !in appleII.calls)
        switched.start(config())
        assertTrue("the IIgs stopped before the II started", "stop" in iigs.calls)
        assertEquals("init", appleII.calls.first { it != "stop" })
    }

    @Test
    fun aSaveStateLoadsBeforeTheFirstFrame() = runBlocking {
        val result = machine.start(config()) { listOf(loadState("x.yaml").let { "loaded $it" }) }
        assertEquals(StartResult.Started(listOf("loaded 0")), result)
        assertTrue(engine.calls.indexOf("loadState") < engine.calls.indexOf("run"))
    }

    /** Loading a state puts the disks in again, taking WRITE PROTECT from the file. */
    @Test
    fun writeProtectIsSetAfterASaveStateLoads() = runBlocking {
        machine.start(config().copy(writeProtected = listOf(AppleSlots.D2))) { loadState("x.yaml"); emptyList() }
        val protect = engine.calls.indexOf("protect 2 true")
        assertTrue(engine.calls.toString(), engine.calls.indexOf("loadState") < protect && protect < engine.calls.indexOf("run"))
        assertTrue("D1 left alone", "protect 1 true" !in engine.calls)
    }

    @Test
    fun abandonStopsCallsFromTheUi() = runBlocking {
        machine.start(config())
        machine.abandon()
        assertFalse(machine.alive)
        assertEquals(null, machine.ifAlive { reset() })
    }
}
