package com.rainbowdev.pocket.core

import com.pocket6502.core.AppleModel
import com.rainbowdev.pocket.saves.MachineRig
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineSettingsUiTest {
    private val rig = MachineRig()
    private val ui = rig.ui
    private val machineUi = rig.machineUi
    private val dialog = rig.dialog
    private val engine = rig.engine

    private val store = object : MachineSettingsStore {
        val speeds = mutableMapOf<MachineSpeeds, Int>()
        override fun speedPercent(speeds: MachineSpeeds) = this.speeds[speeds] ?: MachineSpeeds.STOCK_PERCENT
        override fun setSpeedPercent(speeds: MachineSpeeds, percent: Int) { this.speeds[speeds] = percent }
        override var audioMuted = false
        override var speakerVolumePercent = 50
        override var soundCardVolumePercent = 50
        override var videoModeIndex = 0
        override var showBorder = true
        override var modelId: Int? = null
        override fun setModel(model: MachineModel) { modelId = model.storedId }
        /** The models kept as their group's last used, in order. */
        val keptModels = mutableListOf<MachineModel>()
        override fun lastModelId(group: ModelGroup): Int? = keptModels.lastOrNull { it.group == group }?.storedId
        override fun setLastModel(model: MachineModel) { keptModels += model }
    }
    private val settings = MachineSettingsUi(machineUi, ui, rig.machine, MachineSettings(rig.machine, store), store, AppLog.NONE)

    @After
    fun tearDown() = rig.close()

    private val appleII = AppleModel.entries.first { it.isAppleII && it != AppleModel.DEFAULT }

    @Test
    fun aModelIsKeptWithItsOwnSpeeds() {
        store.speeds[AppleModel.IIGS.speeds] = AppleModel.IIGS.speeds.presets.last()
        settings.useModel(AppleModel.IIGS)
        assertEquals(AppleModel.IIGS, machineUi.current.model)
        assertEquals(AppleModel.IIGS.nativeId, store.modelId)
        assertEquals(listOf<MachineModel>(AppleModel.IIGS), store.keptModels)
        assertEquals(AppleModel.IIGS.speeds.presets.last(), machineUi.current.speedPercent)
        settings.useModel(appleII)
        assertEquals(appleII.storedId, store.lastModelId(AppleModel.APPLE_II_GROUP))
        assertEquals(appleII, machineUi.current.lastModels.forGame(AppleModel.APPLE_II_GROUP))
    }

    @Test
    fun aSpeedIsShownAndKeptForItsModel() = runBlocking {
        settings.useModel(AppleModel.DEFAULT)
        val preset = machineUi.current.speedPresets.last { it != machineUi.current.speedPercent }
        settings.selectSpeed(preset)
        assertEquals(preset, machineUi.current.speedPercent)
        assertEquals(preset, store.speeds[AppleModel.DEFAULT.speeds])
    }

    @Test
    fun theMockingboardIsReadOnlyOnTheIigs() = runBlocking {
        engine.mockingboard = 1
        settings.readSoundCard()
        assertNull("the II/IIe Mockingboard isn't in a Control Panel", machineUi.current.soundCard.on)
        settings.useModel(AppleModel.IIGS)
        settings.readSoundCard()
        assertEquals(true, machineUi.current.soundCard.on)
    }

    @Test
    fun switchingTheMockingboardBeforeTheIigsRanSaysToStartIt() = runBlocking {
        settings.useModel(AppleModel.IIGS)
        assertFalse(settings.switchSoundCard(true))
        assertEquals("Start the IIgs once, then switch the Mockingboard.", dialog.current)
    }

    @Test
    fun switchingTheMockingboardOnARunningIigsAsksForARestart() = runBlocking {
        settings.useModel(AppleModel.IIGS)
        rig.boot.bootDrives(null, romChoice = null)
        engine.mockingboard = 0
        settings.readSoundCard()
        assertTrue(settings.switchSoundCard(true))
        assertEquals(true, machineUi.current.soundCard.on)
        assertTrue("set mockingboard true" in engine.calls)
        assertFalse("already on: nothing to do", settings.switchSoundCard(true))
    }
}
