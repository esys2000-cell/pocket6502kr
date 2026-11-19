package com.rainbowdev.pocket.core

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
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
        override var soundCardVolumePercent = 50
        val videoModes = mutableMapOf<String, Int>()
        override fun videoMode(modes: VideoModes) = modes.keptOrDefault(videoModes[modes.settingKey])
        override fun setVideoMode(modes: VideoModes, mode: VideoModeChoice) { videoModes[modes.settingKey] = mode.index }
        override var showBorder = true
        override var fastLoading = false
        /** What's kept in each ports' [ControlPortHardware.id]. */
        val controlPorts = mutableMapOf<String, List<String>>()
        override fun controlPorts(hardware: ControlPortHardware) = controlPorts[hardware.id]
        override fun setControlPorts(ports: ControlPorts) { controlPorts[ports.hardware.id] = ports.stored }
        override var modelId: Int? = null
        override fun setModel(model: MachineModel) { modelId = model.storedId }
        override fun lastModelId(group: ModelGroup): Int? = null
        override fun setLastModel(model: MachineModel) = Unit
    }

    /**
     * A machine that refuses speeds over 400 % (the real core stops at 390),
     * with each model's engine limits as the engines report them: AppleWin
     * 50..390 (jni_lifecycle.cpp), KEGS 37..286 (kegs_machine.h).
     */
    private class PickyEngine : FakeEngine() {
        val applied = mutableListOf<String>()
        override fun setSpeedPercent(percent: Int): Int =
            if (percent > 400) -1 else percent.also { applied += "speed $it" }
        override fun setVideoMode(index: Int): Int = if (index > 3) -2 else 0
        override fun setAudioMuted(muted: Boolean) { applied += "muted $muted" }
        override fun showBorder(on: Boolean) { applied += "border $on" }
        override fun setFastLoading(on: Boolean) { applied += "fast loading $on" }
        override fun speedLimits(model: MachineModel): IntRange =
            if (model == OrbModel.GRAND) 37..286 else 50..390
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val engine = PickyEngine()
    private val machine = MachineController(engine, executor.asCoroutineDispatcher())
    private val store = MemoryStore()
    private val settings = MachineSettings(machine, store)
    private val full = OrbModel.MARK_III_PLUS
    private val grand = OrbModel.GRAND

    @After
    fun tearDown() = executor.shutdown()

    private fun startMachine() = runBlocking {
        machine.start(engineStart())
        engine.applied.clear()
    }

    @Test
    fun withNothingRunningAChangeIsOnlyStored() {
        assertEquals(MachineSettings.Change.Saved, settings.speed(full, 200))
        assertEquals(200, settings.speedPercent(full))
        assertTrue(engine.applied.isEmpty())
    }

    @Test
    fun aRunningMachineGetsTheChangeAndItIsStored() {
        startMachine()
        assertEquals(MachineSettings.Change.Saved, settings.speed(full, 200))
        assertEquals(listOf("speed 200"), engine.applied)
        assertEquals(200, settings.speedPercent(full))
    }

    @Test
    fun aRefusedChangeIsNotStored() {
        startMachine()
        val change = settings.speed(full, 999)
        assertEquals(MachineSettings.Change.Failed("Speed change failed (code -1)"), change)
        assertEquals(100, settings.speedPercent(full))
    }

    @Test
    fun eachMachineKeepsItsOwnSpeed() {
        settings.speed(full, 300)
        settings.speed(grand, 286)
        assertEquals(300, settings.speedPercent(full))
        assertEquals("the Mark II shares the Mark I/Mark III's speeds", 300, settings.speedPercent(OrbModel.MARK_II))
        assertEquals(286, settings.speedPercent(grand))
    }

    @Test
    fun theGrandStartsAtStockSpeed() {
        settings.speed(full, 50)
        assertEquals("2.8 MHz, not the Mark III's 0.5X", MachineSpeeds.STOCK_PERCENT, settings.speedPercent(grand))
    }

    @Test
    fun theVideoModeIsStoredEvenIfRefused() {
        startMachine()
        assertTrue("the engine refuses modes past 3", settings.videoMode(OrbVideoMode.MODES, OrbVideoMode.AMBER) is MachineSettings.Change.Failed)
        assertEquals("kept for the next start all the same", OrbVideoMode.AMBER, store.videoMode(OrbVideoMode.MODES))
    }

    @Test
    fun eachSetOfModesKeepsItsOwnPick() {
        settings.videoMode(OrbVideoMode.MODES, OrbVideoMode.TV)
        assertEquals("the Kit's LCD, though it shares the Orb's index 0", KitVideoMode.LCD, settings.videoMode(KitModel.ONE))
        settings.videoMode(KitVideoMode.MODES, KitVideoMode.LCD)
        assertEquals("the Orb's TV, not forgotten for the Kit's pick", OrbVideoMode.TV, settings.videoMode(OrbModel.MARK_I))
        assertEquals("a model without modes has none", null, settings.videoMode(OrbModel.GRAND))
    }

    @Test
    fun aModeOfAnotherSetIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { settings.videoMode(OrbVideoMode.MODES, KitVideoMode.LCD) }
    }

    @Test
    fun muteIsStoredAndApplied() {
        settings.audioMuted(true)
        assertTrue(store.audioMuted)
        assertFalse("nothing runs: not sent", engine.applied.isNotEmpty())
        startMachine()
        settings.audioMuted(false)
        assertEquals(listOf("muted false"), engine.applied)
    }

    @Test
    fun theBorderIsStoredAndAppliedAtOnce() {
        settings.showBorder(false)
        assertFalse(store.showBorder)
        assertTrue("nothing runs: not sent", engine.applied.isEmpty())
        startMachine()
        settings.showBorder(true)
        assertEquals(listOf("border true"), engine.applied)
        assertTrue(store.showBorder)
    }

    @Test
    fun aNewMachineStartsWithTheBorderAsSet() = runBlocking {
        machine.start(engineStart(showBorder = false))
        assertTrue(engine.applied.toString(), "border false" in engine.applied)
    }

    @Test
    fun fastLoadingIsStoredAndAppliedAtOnce() {
        settings.fastLoading(true)
        assertTrue(store.fastLoading)
        assertTrue("nothing runs: not sent", engine.applied.isEmpty())
        startMachine()
        settings.fastLoading(false)
        assertEquals(listOf("fast loading false"), engine.applied)
        assertFalse(store.fastLoading)
    }

    @Test
    fun aNewMachineStartsWithFastLoadingAsSet() = runBlocking {
        machine.start(engineStart(fastLoading = true))
        assertTrue(engine.applied.toString(), "fast loading true" in engine.applied)
    }

    /** A core whose top set speed is 2x: the 300 % preset must drop out. */
    private class SlowCoreEngine : FakeEngine() {
        override fun speedLimits(model: MachineModel): IntRange = 50..200
    }

    @Test
    fun presetsOutsideTheCoresLimitsAreLeftOut() {
        val slow = MachineSettings(MachineController(SlowCoreEngine(), executor.asCoroutineDispatcher()), store)
        assertEquals(listOf(50, 100, 200), slow.speedPresets(full))
        assertEquals(listOf(300), slow.rejectedSpeedPresets(full))
        assertEquals(200, slow.fastestSpeedPercent(full))
    }

    @Test
    fun theShippedPresetsAllFitTheLimitsTheirEngineReports() {
        assertEquals(OrbSpeeds.MARK.presets, settings.speedPresets(full))
        assertTrue(settings.rejectedSpeedPresets(full).isEmpty())
        assertEquals("pasting runs at the engine's top speed", 390, settings.fastestSpeedPercent(full))

        assertEquals(listOf(37, 100, 286), settings.speedPresets(grand))
        assertTrue(settings.rejectedSpeedPresets(grand).isEmpty())
        assertEquals("pasting on the Grand runs at 8 MHz", 286, settings.fastestSpeedPercent(grand))
    }
}
