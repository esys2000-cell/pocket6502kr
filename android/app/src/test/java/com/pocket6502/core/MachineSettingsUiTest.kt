package com.pocket6502.core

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
        override var videoShaderId = ShaderCatalog.OFF.id
        val shaderSettings = mutableMapOf<String, Int>()
        override fun setShaderSettingPercent(key: String, percent: Int) { shaderSettings[key] = percent }
    }
    private val settings = MachineSettingsUi(ui, rig.machine, MachineSettings(rig.machine, store), store, AppLog.NONE)

    @After
    fun tearDown() = rig.close()

    private val appleII = AppleModel.entries.first { it.isAppleII && it != AppleModel.DEFAULT }

    @Test
    fun aModelIsKeptWithItsOwnSpeeds() {
        store.speeds[AppleModel.IIGS.speeds] = AppleModel.IIGS.speeds.presets.last()
        settings.useModel(AppleModel.IIGS)
        assertEquals(AppleModel.IIGS, ui.current.model)
        assertEquals(AppleModel.IIGS.nativeId, store.modelId)
        assertEquals(listOf<MachineModel>(AppleModel.IIGS), store.keptModels)
        assertEquals(AppleModel.IIGS.speeds.presets.last(), ui.current.speedPercent)
        settings.useModel(appleII)
        assertEquals(appleII.storedId, store.lastModelId(AppleModel.APPLE_II_GROUP))
        assertEquals(appleII, ui.current.lastModels.forGame(AppleModel.APPLE_II_GROUP))
    }

    @Test
    fun aSpeedIsShownAndKeptForItsModel() = runBlocking {
        settings.useModel(AppleModel.DEFAULT)
        val preset = ui.current.speedPresets.last { it != ui.current.speedPercent }
        settings.selectSpeed(preset)
        assertEquals(preset, ui.current.speedPercent)
        assertEquals(preset, store.speeds[AppleModel.DEFAULT.speeds])
    }

    @Test
    fun shaderSettingsAreKeptInRangeAndReset() {
        val spec = ShaderCatalog.all.first { it.settings.isNotEmpty() }
        val setting = spec.settings.first()
        val key = ShaderCatalog.settingKey(spec, setting)
        settings.selectVideoShader(spec.id)
        assertEquals(spec, ui.current.videoShader)
        assertEquals(spec.id, store.videoShaderId)
        settings.setShaderSettingPercent(key, 250)
        assertEquals(100, ui.current.shaderSettingPercents[key])
        settings.resetShaderSettings(spec.id)
        assertEquals(setting.defaultPercent, store.shaderSettings[key])
    }

    @Test
    fun theMockingboardIsReadOnlyOnTheIigs() = runBlocking {
        engine.mockingboard = 1
        settings.readSoundCard()
        assertNull("the II/IIe Mockingboard isn't in a Control Panel", ui.current.soundCard.on)
        settings.useModel(AppleModel.IIGS)
        settings.readSoundCard()
        assertEquals(true, ui.current.soundCard.on)
    }

    @Test
    fun switchingTheMockingboardBeforeTheIigsRanSaysToStartIt() = runBlocking {
        settings.useModel(AppleModel.IIGS)
        assertFalse(settings.switchSoundCard(true))
        assertEquals("Start the IIgs once, then switch the Mockingboard.", ui.current.errorMsg)
    }

    @Test
    fun switchingTheMockingboardOnARunningIigsAsksForARestart() = runBlocking {
        settings.useModel(AppleModel.IIGS)
        rig.boot.bootDrives(null, romChoice = null)
        engine.mockingboard = 0
        settings.readSoundCard()
        assertTrue(settings.switchSoundCard(true))
        assertEquals(true, ui.current.soundCard.on)
        assertTrue("set mockingboard true" in engine.calls)
        assertFalse("already on: nothing to do", settings.switchSoundCard(true))
    }
}
