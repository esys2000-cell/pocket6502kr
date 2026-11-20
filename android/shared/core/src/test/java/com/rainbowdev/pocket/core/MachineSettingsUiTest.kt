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

    private val store = MemoryMachineSettingsStore()
    private val settings = MachineSettingsUi(machineUi, ui, rig.machine, MachineSettings(rig.machine, store), store, AppLog.NONE)

    @After
    fun tearDown() = rig.close()

    private val mark = OrbModel.entries.first { (it.group == OrbModel.MARK_GROUP) && it != OrbModel.DEFAULT }

    @Test
    fun aModelIsKeptWithItsOwnSpeeds() {
        store.speeds[OrbModel.GRAND.speeds] = OrbModel.GRAND.speeds.presets.last()
        settings.useModel(OrbModel.GRAND, ModelUse.GROUPS_FROM_NOW_ON)
        assertEquals(OrbModel.GRAND, machineUi.current.model)
        assertEquals(OrbModel.GRAND.storedId, store.modelId)
        assertEquals(listOf<MachineModel>(OrbModel.GRAND), store.keptModels)
        assertEquals(OrbModel.GRAND.speeds.presets.last(), machineUi.current.speedPercent)
        settings.useModel(mark, ModelUse.GROUPS_FROM_NOW_ON)
        assertEquals(mark.storedId, store.lastModelId(OrbModel.MARK_GROUP))
        assertEquals(mark, machineUi.current.lastModels.forGame(OrbModel.MARK_GROUP))
    }

    @Test
    fun aGameOnItsOwnModelLeavesItsGroupsModelAsItWas() {
        settings.useModel(OrbModel.DEFAULT, ModelUse.GROUPS_FROM_NOW_ON)
        settings.useModel(mark, ModelUse.GROUPS_UNCHANGED)
        assertEquals("the machine is on the game's model", mark, machineUi.current.model)
        assertEquals("and keeps it, to come back to", mark.storedId, store.modelId)
        assertEquals("games on AUTO still start on the group's", OrbModel.DEFAULT, machineUi.current.lastModels.forGame(OrbModel.MARK_GROUP))
        assertEquals(OrbModel.DEFAULT.storedId, store.lastModelId(OrbModel.MARK_GROUP))
    }

    @Test
    fun aModelShowsTheVideoModeItsModesKeep() {
        store.videoModes[OrbVideoMode.MODES.settingKey] = OrbVideoMode.AMBER.index
        settings.useModel(KitModel.ONE, ModelUse.GROUPS_FROM_NOW_ON)
        assertEquals("the Kit's own, not the Orb's AMBER", KitVideoMode.LCD, machineUi.current.videoMode)
        settings.useModel(OrbModel.GRAND, ModelUse.GROUPS_FROM_NOW_ON)
        assertNull("the Grand has no modes", machineUi.current.videoMode)
        settings.useModel(mark, ModelUse.GROUPS_FROM_NOW_ON)
        assertEquals("back on a Mark, its AMBER", OrbVideoMode.AMBER, machineUi.current.videoMode)
    }

    @Test
    fun aVideoModeIsShownAndKeptForItsModels() {
        settings.useModel(mark, ModelUse.GROUPS_FROM_NOW_ON)
        settings.selectVideoMode(OrbVideoMode.TV.index)
        assertEquals(OrbVideoMode.TV, machineUi.current.videoMode)
        assertEquals(OrbVideoMode.TV, store.videoMode(OrbVideoMode.MODES))
        settings.selectVideoMode(3)
        assertEquals("no Orb mode is 3: nothing changes", OrbVideoMode.TV, machineUi.current.videoMode)
    }

    @Test
    fun aSpeedIsShownAndKeptForItsModel() = runBlocking {
        settings.useModel(OrbModel.DEFAULT, ModelUse.GROUPS_FROM_NOW_ON)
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
        settings.useModel(OrbModel.GRAND, ModelUse.GROUPS_FROM_NOW_ON)
        settings.readSoundCard()
        assertEquals(true, machineUi.current.soundCard.on)
    }

    @Test
    fun switchingTheChimeBeforeTheGrandRanSaysToStartIt() = runBlocking {
        settings.useModel(OrbModel.GRAND, ModelUse.GROUPS_FROM_NOW_ON)
        assertFalse(settings.switchSoundCard(true))
        assertEquals("Start the Grand once, then switch the Chime.", dialog.current)
    }

    @Test
    fun switchingTheChimeOnARunningGrandAsksForARestart() = runBlocking {
        settings.useModel(OrbModel.GRAND, ModelUse.GROUPS_FROM_NOW_ON)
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
        machineUi.update { it.switchedTo(KitModel.ONE) }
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
        machineUi.update { it.switchedTo(KitModel.ONE) }
        settings.plug(1, stick)
        settings.plug(2, stick)
        assertEquals(emptyMap<String, List<String>>(), store.controlPorts)
        assertEquals(KitModel.PORTS.default, machineUi.current.controlPorts)
    }

    @Test
    fun aRefusedChangeIsKeptForTheNextStartAndReported() = runBlocking {
        machineUi.update { it.switchedTo(KitModel.ONE) }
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
        settings.useModel(KitModel.ONE, ModelUse.GROUPS_FROM_NOW_ON)
        assertNull(machineUi.current.stickPort)
        settings.useModel(OrbModel.DEFAULT, ModelUse.GROUPS_FROM_NOW_ON)
        assertNull(machineUi.current.controlPorts)
    }
}
