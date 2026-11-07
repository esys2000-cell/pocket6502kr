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
    private val bridge = FakeMachineBridge()
    private val machine = MachineController(bridge, executor.asCoroutineDispatcher())

    @After
    fun tearDown() = executor.shutdown()

    private fun config(hd: String? = null, model: AppleModel = AppleModel.II) = MachineConfig(
        diskPath = "d1.dsk", disk2Path = null, hdPath = hd, modelId = model.nativeId, romDirectory = null,
        videoModeIndex = 0, speedPercent = 100, speakerVolumePercent = 50,
        mockingboardVolumePercent = 50, audioMuted = false
    )

    @Test
    fun startAppliesSettingsThenRunsOnTheControlThread() = runBlocking {
        val result = machine.start(config())
        assertTrue(result is StartResult.Started)
        assertTrue(machine.alive)
        assertEquals(listOf("init", "video", "speed", "speaker", "mockingboard", "muted", "caps=true", "paused=false", "run", "paused=false"),
            bridge.calls)
        // The pause applied after start-up may come from any thread; the rest are on the control thread.
        assertTrue("${bridge.calls} ${bridge.threads}", bridge.threads.dropLast(1).all { it.startsWith("EmulatorControl") })
    }

    @Test
    fun aFailedStartLeavesNoMachineAndGivesTheReason() = runBlocking {
        bridge.initResult = -1
        bridge.lastError = "Missing required user-supplied ROM: Apple2e.rom"
        val result = machine.start(config())
        assertEquals(StartResult.Failed("Missing required user-supplied ROM: Apple2e.rom"), result)
        assertFalse(machine.alive)
        assertEquals(listOf("init"), bridge.calls)
    }

    @Test
    fun startingAgainStopsTheOldMachineFirst() = runBlocking {
        machine.start(config())
        bridge.calls.clear()
        machine.start(config())
        assertEquals("stop", bridge.calls.first())
        assertEquals(1, bridge.calls.count { it == "init" })
    }

    @Test
    fun stopOnlyCallsNativeWhenSomethingRuns() = runBlocking {
        machine.stop()
        assertTrue(bridge.calls.isEmpty())
        machine.start(config())
        machine.stop()
        assertFalse(machine.alive)
        assertEquals("stop", bridge.calls.last())
    }

    @Test
    fun aMachineStartsPausedWhenAMenuIsAlreadyOpen() = runBlocking {
        machine.setPaused(PauseReason.MENU, true)
        // Nothing runs yet: no native call.
        assertTrue(bridge.calls.isEmpty())
        machine.start(config())
        assertTrue(bridge.calls.indexOf("paused=true") < bridge.calls.indexOf("run"))
        assertEquals(true, bridge.paused)
        assertFalse(machine.acceptsGameKeys())
    }

    @Test
    fun itRunsOnlyWhenEveryReasonIsGone() = runBlocking {
        machine.start(config())
        machine.setPaused(PauseReason.UI, true)
        machine.setPaused(PauseReason.BACKGROUND, true)
        machine.setPaused(PauseReason.UI, false)
        assertEquals(true, bridge.paused)
        machine.setPaused(PauseReason.BACKGROUND, false)
        assertEquals(false, bridge.paused)
        assertTrue(machine.acceptsGameKeys())
    }

    @Test
    fun aHoldKeepsItPausedEvenWithNoReason() = runBlocking {
        machine.start(config())
        machine.holdingPause {
            assertEquals(true, bridge.paused)
            assertTrue(machine.pauseWanted())
        }
        assertEquals(false, bridge.paused)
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
        assertEquals(true, bridge.paused)
        machine.release()
        assertEquals(false, bridge.paused)
    }

    @Test
    fun anUnpauseThatOvertakesAPauseStillWins() = runBlocking {
        machine.start(config())
        // Thread A pauses, and stops inside the native call...
        val gate = java.util.concurrent.CountDownLatch(1)
        bridge.pauseGate = gate
        val a = Thread { machine.setPaused(PauseReason.UI, true) }.apply { start() }
        assertTrue(bridge.atPauseGate.await(5, java.util.concurrent.TimeUnit.SECONDS))
        // ...while thread B unpauses. B must not get its native call in first.
        val b = Thread { machine.setPaused(PauseReason.UI, false) }.apply { start() }
        Thread.sleep(100)
        gate.countDown()
        a.join(5_000)
        b.join(5_000)
        assertFalse(machine.pauseWanted())
        assertEquals("the machine was left paused with no reason: ${bridge.calls}", false, bridge.paused)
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
        assertEquals(ResetAction.COLD_BOOT, machine.resetAction(running = false, hardDiskInDrive = false))
        assertEquals(ResetAction.COLD_BOOT, machine.resetAction(running = false, hardDiskInDrive = true))
    }

    @Test
    fun resetOfAFloppyGameIsAWarmReset() = runBlocking {
        machine.start(config())
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, hardDiskInDrive = false))
    }

    /** The HD RESET bug: a hard disk put in while running can't boot from a reset. */
    @Test
    fun resetAfterPuttingAHardDiskInRestarts() = runBlocking {
        machine.start(config(hd = null))
        assertEquals(ResetAction.RESTART, machine.resetAction(running = true, hardDiskInDrive = true))
    }

    @Test
    fun resetOfAMachineStartedWithTheHardDiskIsAWarmReset() = runBlocking {
        machine.start(config(hd = "total replay.hdv"))
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, hardDiskInDrive = true))
        // Restarted with the hard disk in: from then on a reset boots it.
        machine.start(config(hd = null))
        assertEquals(ResetAction.RESTART, machine.resetAction(running = true, hardDiskInDrive = true))
        machine.start(config(hd = "total replay.hdv"))
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, hardDiskInDrive = true))
    }

    /** KEGS's reset is the IIgs's Ctrl-Reset, which doesn't start the disks: restart instead. */
    @Test
    fun resetOfAIigsRestarts() = runBlocking {
        machine.start(config(model = AppleModel.IIGS))
        assertFalse(machine.resetStartsDisks)
        assertEquals(ResetAction.RESTART, machine.resetAction(running = true, hardDiskInDrive = false))
        machine.start(config())
        assertTrue(machine.resetStartsDisks)
        assertEquals(ResetAction.WARM_RESET, machine.resetAction(running = true, hardDiskInDrive = false))
    }

    @Test
    fun aSaveStateLoadsBeforeTheFirstFrame() = runBlocking {
        val result = machine.start(config()) { listOf(nativeLoadState("x.yaml").let { "loaded $it" }) }
        assertEquals(StartResult.Started(listOf("loaded 0")), result)
        assertTrue(bridge.calls.indexOf("loadState") < bridge.calls.indexOf("run"))
    }

    /** Loading a state puts the disks in again, taking WRITE PROTECT from the file. */
    @Test
    fun writeProtectIsSetAfterASaveStateLoads() = runBlocking {
        machine.start(config().copy(drive2Protected = true)) { nativeLoadState("x.yaml"); emptyList() }
        val protect = bridge.calls.indexOf("protect 2 true")
        assertTrue(bridge.calls.toString(), bridge.calls.indexOf("loadState") < protect && protect < bridge.calls.indexOf("run"))
        assertTrue("D1 left alone", "protect 1 true" !in bridge.calls)
    }

    @Test
    fun abandonStopsCallsFromTheUi() = runBlocking {
        machine.start(config())
        machine.abandon()
        assertFalse(machine.alive)
        assertEquals(null, machine.ifAlive { nativeReset() })
    }
}
