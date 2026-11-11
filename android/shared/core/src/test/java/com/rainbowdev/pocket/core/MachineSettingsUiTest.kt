package com.rainbowdev.pocket.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking

class MachineSettingsUiTest {
    private val rig = EngineRig()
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
        override var joystickPort: Int? = null
        override fun setJoystickPort(port: Int) { joystickPort = port }
        override var portDevice: Int? = null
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

    private val mark = OrbModel.entries.first { (it.group == OrbModel.MARK_GROUP) && it != OrbModel.DEFAULT }

    @Test
    fun aModelIsKeptWithItsOwnSpeeds() {
        store.speeds[OrbModel.GRAND.speeds] = OrbModel.GRAND.speeds.presets.last()
        settings.useModel(OrbModel.GRAND)
        assertEquals(OrbModel.GRAND, machineUi.current.model)
        assertEquals(OrbModel.GRAND.storedId, store.modelId)
        assertEquals(listOf<MachineModel>(OrbModel.GRAND), store.keptModels)
        assertEquals(OrbModel.GRAND.speeds.presets.last(), machineUi.current.speedPercent)
        settings.useModel(mark)
        assertEquals(mark.storedId, store.lastModelId(OrbModel.MARK_GROUP))
        assertEquals(mark, machineUi.current.lastModels.forGame(OrbModel.MARK_GROUP))
    }

    @Test
    fun aSpeedIsShownAndKeptForItsModel() = runBlocking {
        settings.useModel(OrbModel.DEFAULT)
        val preset = machineUi.current.speedPresets.last { it != machineUi.current.speedPercent }
        settings.selectSpeed(preset)
        assertEquals(preset, machineUi.current.speedPercent)
        assertEquals(preset, store.speeds[OrbModel.DEFAULT.speeds])
    }

    @Test
    fun theChimeIsReadOnlyOnTheGrand() = runBlocking {
        engine.soundCardIn = 1
        settings.readSoundCard()
        assertNull("the Mark I/Mark III Chime isn't in a Control Panel", machineUi.current.soundCard.on)
        settings.useModel(OrbModel.GRAND)
        settings.readSoundCard()
        assertEquals(true, machineUi.current.soundCard.on)
    }

    @Test
    fun switchingTheChimeBeforeTheGrandRanSaysToStartIt() = runBlocking {
        settings.useModel(OrbModel.GRAND)
        assertFalse(settings.switchSoundCard(true))
        assertEquals("Start the Grand once, then switch the Chime.", dialog.current)
    }

    @Test
    fun switchingTheChimeOnARunningGrandAsksForARestart() = runBlocking {
        settings.useModel(OrbModel.GRAND)
        rig.start()
        engine.soundCardIn = 0
        settings.readSoundCard()
        assertTrue(settings.switchSoundCard(true))
        assertEquals(true, machineUi.current.soundCard.on)
        assertTrue("set soundCard true" in engine.calls)
        assertFalse("already on: nothing to do", settings.switchSoundCard(true))
    }

    @Test
    fun aJoystickPortIsShownAndKeptForTheModelsWithAChoice() {
        machineUi.update { it.copy(model = KitModel.ONE) }
        assertEquals(KitModel.PORTS.default, machineUi.current.joystickPort)
        settings.selectJoystickPort(0)
        assertEquals(0, machineUi.current.joystickPort)
        assertEquals(0, store.joystickPort)
        settings.selectJoystickPort(2)  // no such port
        assertEquals(0, machineUi.current.joystickPort)
    }

    @Test
    fun aPortDeviceIsPluggedInAndKeptAndFollowsTheStick() = runBlocking {
        machineUi.update { it.copy(model = KitModel.ONE) }
        rig.start()
        settings.selectJoystickPort(0)
        assertFalse("nothing in to move", engine.calls.any { it.startsWith("plug") })
        settings.selectPortDevice(KitPortDevice.MOUSE)
        assertEquals(KitPortDevice.MOUSE, machineUi.current.portDevice)
        assertEquals(KitPortDevice.MOUSE.index, store.portDevice)
        settings.selectJoystickPort(1)
        settings.selectPortDevice(null)
        assertNull(store.portDevice)
        assertFalse(machineUi.current.mouseIn)
        assertEquals(
            listOf("plug PluggedIn(device=0, port=1)", "plug PluggedIn(device=0, port=0)", "plug null"),
            engine.calls.filter { it.startsWith("plug") }
        )
    }

    @Test
    fun aRefusedPortDeviceIsKeptForTheNextStartAndReported() = runBlocking {
        machineUi.update { it.copy(model = KitModel.ONE) }
        rig.start()
        engine.plugTaken = false
        settings.selectPortDevice(KitPortDevice.DIALS)
        assertEquals("Port device change failed", dialog.current)
        assertEquals(KitPortDevice.DIALS.index, store.portDevice)
        assertEquals(KitPortDevice.DIALS, machineUi.current.portDevice)
    }

    @Test
    fun aModelThatTakesNoPortDeviceTakesNoPick() {
        settings.selectPortDevice(KitPortDevice.MOUSE)
        assertNull(machineUi.current.pickedPortDevice)
        assertNull(store.portDevice)
    }

    @Test
    fun aModelWithNoChoiceOfPortsTakesNoPick() {
        settings.selectJoystickPort(0)
        assertNull(machineUi.current.joystickPort)
        assertNull(store.joystickPort)
    }
}
