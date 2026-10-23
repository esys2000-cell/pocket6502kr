package com.pocket6502.core

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors

class MachineSettingsTest {
    private class MemoryStore : MachineSettingsStore {
        override var speedPercent = 100
        override var audioMuted = false
        override var speakerVolumePercent = 50
        override var mockingboardVolumePercent = 50
        override var videoModeIndex = 0
    }

    /** A machine that refuses speeds over 400 %, as the core does. */
    private class PickyBridge : EmulatorBridgeApi by FakeMachineBridge() {
        val applied = mutableListOf<String>()
        override fun nativeSetSpeedPercent(percent: Int): Int =
            if (percent > 400) -1 else percent.also { applied += "speed $it" }
        override fun nativeSetVideoMode(videoMode: Int): Int = if (videoMode > 3) -2 else 0
        override fun nativeSetAudioMuted(muted: Boolean) { applied += "muted $muted" }
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val bridge = PickyBridge()
    private val machine = MachineController(bridge, executor.asCoroutineDispatcher())
    private val store = MemoryStore()
    private val settings = MachineSettings(machine, store)

    @After
    fun tearDown() = executor.shutdown()

    private fun startMachine() = runBlocking {
        machine.start(MachineConfig(null, null, null, 0, null, 0, 100, 50, 50, false))
        bridge.applied.clear()
    }

    @Test
    fun withNothingRunningAChangeIsOnlyStored() {
        assertEquals(MachineSettings.Change.Saved, settings.speed(200))
        assertEquals(200, store.speedPercent)
        assertTrue(bridge.applied.isEmpty())
    }

    @Test
    fun aRunningMachineGetsTheChangeAndItIsStored() {
        startMachine()
        assertEquals(MachineSettings.Change.Saved, settings.speed(200))
        assertEquals(listOf("speed 200"), bridge.applied)
        assertEquals(200, store.speedPercent)
    }

    @Test
    fun aRefusedChangeIsNotStored() {
        startMachine()
        val change = settings.speed(999)
        assertEquals(MachineSettings.Change.Failed("Speed change failed (code -1)"), change)
        assertEquals(100, store.speedPercent)
    }

    @Test
    fun theVideoModeIsStoredEvenIfRefused() {
        startMachine()
        assertTrue(settings.videoMode(9) is MachineSettings.Change.Failed)
        assertEquals(9, store.videoModeIndex)
    }

    @Test
    fun muteIsStoredAndApplied() {
        settings.audioMuted(true)
        assertTrue(store.audioMuted)
        assertFalse("nothing runs: not sent", bridge.applied.isNotEmpty())
        startMachine()
        settings.audioMuted(false)
        assertEquals(listOf("muted false"), bridge.applied)
    }
}
