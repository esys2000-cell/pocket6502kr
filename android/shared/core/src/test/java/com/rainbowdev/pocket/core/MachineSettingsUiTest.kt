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
        /** What's kept in each ports' [ControlPortHardware.id]. */
        val controlPorts = mutableMapOf<String, List<String>>()
        override fun controlPorts(hardware: ControlPortHardware) = controlPorts[hardware.id]
        override fun setControlPorts(ports: ControlPorts) { controlPorts[ports.hardware.id] = ports.stored }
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

    private val mouse = PortOccupant.Device(KitPortDevice.MOUSE)
    private val stick = PortOccupant.Joystick(0)

    @Test
    fun whatsPluggedInIsShownKeptAndWired() = runBlocking {
        machineUi.update { it.copy(model = KitModel.ONE) }
        rig.start()
        settings.plug(0, mouse)
        assertEquals(listOf(mouse, stick), machineUi.current.controlPorts?.occupants)
        assertEquals(listOf("kit-mouse", "joystick-1"), store.controlPorts["kit"])
        settings.plug(0, stick)
        assertEquals("the stick moved; the mouse came out", listOf(stick, PortOccupant.Empty), machineUi.current.controlPorts?.occupants)
        assertEquals(
            listOf("wire [kit-mouse, joystick-1]", "wire [joystick-1, empty]"),
            engine.calls.filter { it.startsWith("wire") }
        )
    }

    @Test
    fun whatsAlreadyInOrCantGoInChangesNothing() {
        machineUi.update { it.copy(model = KitModel.ONE) }
        settings.plug(1, stick)
        settings.plug(2, stick)
        assertEquals(emptyMap<String, List<String>>(), store.controlPorts)
        assertEquals(KitModel.PORTS.default, machineUi.current.controlPorts)
    }

    @Test
    fun aRefusedChangeIsKeptForTheNextStartAndReported() = runBlocking {
        machineUi.update { it.copy(model = KitModel.ONE) }
        rig.start()
        engine.wireTaken = false
        settings.plug(0, mouse)
        assertEquals("Control port change failed", dialog.current)
        assertEquals(listOf("kit-mouse", "joystick-1"), store.controlPorts["kit"])
        assertEquals(listOf(mouse, stick), machineUi.current.controlPorts?.occupants)
    }

    @Test
    fun aModelWithoutControlPortsTakesNoPick() {
        settings.plug(0, stick)
        assertNull(machineUi.current.pickedControlPorts)
        assertEquals(emptyMap<String, List<String>>(), store.controlPorts)
    }

    @Test
    fun aModelShowsWhatsKeptInItsPorts() {
        store.controlPorts["kit"] = listOf("empty", "empty")
        settings.useModel(KitModel.ONE)
        assertNull(machineUi.current.stickPort)
        settings.useModel(OrbModel.DEFAULT)
        assertNull(machineUi.current.controlPorts)
    }
}
