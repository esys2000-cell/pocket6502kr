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
        val speeds = mutableMapOf<MachineSpeeds, Int>()
        override fun speedPercent(speeds: MachineSpeeds): Int =
            speeds.validOrStock(this.speeds[speeds] ?: MachineSpeeds.STOCK_PERCENT)
        override fun setSpeedPercent(speeds: MachineSpeeds, percent: Int) { this.speeds[speeds] = percent }
        override var audioMuted = false
        override var speakerVolumePercent = 50
        override var mockingboardVolumePercent = 50
        override var videoModeIndex = 0
        override var showBorder = true
        override var appleModelId = AppleModel.DEFAULT.nativeId
        override fun lastModelId(group: ModelGroup): Int? = null
        override fun setLastModel(model: MachineModel) = Unit
        override var videoShaderId = ShaderCatalog.OFF.id
        override fun setShaderSettingPercent(key: String, percent: Int) = Unit
    }

    /**
     * A machine that refuses speeds over 400 % (the real core stops at 390),
     * with each model's engine limits as the engines report them: AppleWin
     * 50..390 (jni_lifecycle.cpp), KEGS 37..286 (kegs_machine.h).
     */
    private class PickyBridge : EmulatorBridgeApi by FakeMachineBridge() {
        val applied = mutableListOf<String>()
        override fun nativeSetSpeedPercent(percent: Int): Int =
            if (percent > 400) -1 else percent.also { applied += "speed $it" }
        override fun nativeSetVideoMode(videoMode: Int): Int = if (videoMode > 3) -2 else 0
        override fun nativeSetAudioMuted(muted: Boolean) { applied += "muted $muted" }
        override fun nativeSetShowBorder(show: Boolean) { applied += "border $show" }
        override fun speedLimitsFor(modelId: Int): IntRange =
            if (modelId == AppleModel.IIGS.nativeId) 37..286 else 50..390
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val bridge = PickyBridge()
    private val machine = MachineController(bridge, executor.asCoroutineDispatcher())
    private val store = MemoryStore()
    private val settings = MachineSettings(machine, store)
    private val iie = AppleModel.IIE_ENHANCED
    private val iigs = AppleModel.IIGS

    @After
    fun tearDown() = executor.shutdown()

    private fun startMachine() = runBlocking {
        machine.start(MachineConfig(emptyMap(), 0, null, 0, 100, 50, 50, false))
        bridge.applied.clear()
    }

    @Test
    fun withNothingRunningAChangeIsOnlyStored() {
        assertEquals(MachineSettings.Change.Saved, settings.speed(iie, 200))
        assertEquals(200, settings.speedPercent(iie))
        assertTrue(bridge.applied.isEmpty())
    }

    @Test
    fun aRunningMachineGetsTheChangeAndItIsStored() {
        startMachine()
        assertEquals(MachineSettings.Change.Saved, settings.speed(iie, 200))
        assertEquals(listOf("speed 200"), bridge.applied)
        assertEquals(200, settings.speedPercent(iie))
    }

    @Test
    fun aRefusedChangeIsNotStored() {
        startMachine()
        val change = settings.speed(iie, 999)
        assertEquals(MachineSettings.Change.Failed("Speed change failed (code -1)"), change)
        assertEquals(100, settings.speedPercent(iie))
    }

    @Test
    fun eachMachineKeepsItsOwnSpeed() {
        settings.speed(iie, 300)
        settings.speed(iigs, 286)
        assertEquals(300, settings.speedPercent(iie))
        assertEquals("the II Plus shares the II/IIe's speeds", 300, settings.speedPercent(AppleModel.II_PLUS))
        assertEquals(286, settings.speedPercent(iigs))
    }

    @Test
    fun theIigsStartsAtStockSpeed() {
        settings.speed(iie, 50)
        assertEquals("2.8 MHz, not the IIe's 0.5X", MachineSpeeds.STOCK_PERCENT, settings.speedPercent(iigs))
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

    @Test
    fun theBorderIsStoredAndAppliedAtOnce() {
        settings.showBorder(false)
        assertFalse(store.showBorder)
        assertTrue("nothing runs: not sent", bridge.applied.isEmpty())
        startMachine()
        settings.showBorder(true)
        assertEquals(listOf("border true"), bridge.applied)
        assertTrue(store.showBorder)
    }

    @Test
    fun aNewMachineStartsWithTheBorderAsSet() = runBlocking {
        machine.start(MachineConfig(emptyMap(), 0, null, 0, 100, 50, 50, false, showBorder = false))
        assertTrue(bridge.applied.toString(), "border false" in bridge.applied)
    }

    /** A core whose top set speed is 2x: the 300 % preset must drop out. */
    private class SlowCoreBridge : EmulatorBridgeApi by FakeMachineBridge() {
        override fun speedLimitsFor(modelId: Int): IntRange = 50..200
    }

    @Test
    fun presetsOutsideTheCoresLimitsAreLeftOut() {
        val slow = MachineSettings(MachineController(SlowCoreBridge(), executor.asCoroutineDispatcher()), store)
        assertEquals(listOf(50, 100, 200), slow.speedPresets(iie))
        assertEquals(listOf(300), slow.rejectedSpeedPresets(iie))
        assertEquals(200, slow.fastestSpeedPercent(iie))
    }

    @Test
    fun theShippedPresetsAllFitTheLimitsTheirEngineReports() {
        assertEquals(AppleSpeeds.II.presets, settings.speedPresets(iie))
        assertTrue(settings.rejectedSpeedPresets(iie).isEmpty())
        assertEquals("pasting runs at AppleWin's top speed", 390, settings.fastestSpeedPercent(iie))

        assertEquals(listOf(37, 100, 286), settings.speedPresets(iigs))
        assertTrue(settings.rejectedSpeedPresets(iigs).isEmpty())
        assertEquals("pasting on the IIgs runs at 8 MHz", 286, settings.fastestSpeedPercent(iigs))
    }
}
