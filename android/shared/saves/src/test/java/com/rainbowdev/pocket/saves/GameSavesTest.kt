package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitPortDevice
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.KitVideoMode
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelUse
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.OrbVideoMode
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.switchedTo
import com.rainbowdev.pocket.roms.OrbRoms
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameSavesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    /** An app with the Orb and the Kit (as [com.rainbowdev.pocket.ui.AppMachines] wires them), running the Orb. */
    private val rig = MachineRig(slots = OrbSlots.ALL + KitSlots.ALL)
    private val models = ModelCatalog(
        OrbModel.entries + KitModel.entries, OrbModel.DEFAULT, OrbModel.CATALOG.keyboards.profileFormat
    )
    private val engine = rig.engine
    private val machine = rig.machine
    private val drives = rig.drives
    private val ui = rig.ui
    private val machineUi = rig.machineUi
    private val running = rig.running
    private val session = rig.session
    private val dialog = rig.dialog
    private val display = rig.display
    private val boot = rig.boot

    private val list = MemorySaveList()

    private val files by lazy { FakeSaveFiles(tmp.root).apply { copies += "hash-Gate.2mg" } }

    private val setting = object : SessionSetting { override var mode = SessionOnStart.CONTINUE }
    /** SAVES → AUTOSAVE SESSION as the screen shows it. */
    private var mode: SessionOnStart
        get() = session.current.onStart
        set(value) { session.update { it.copy(onStart = value) } }
    private val shader = MemoryShader()
    private val saves by lazy { GameSaves(
        machine, boot, rig.disks, machineUi, session, ui, display, shader, list, SaveStateCapture(drives, files), SaveStateDisks(drives, files),
        models = models, roms = OrbRoms.catalog, useModel = { model -> rig.useModel(model, ModelUse.GROUPS_FROM_NOW_ON) }, sessionSetting = setting, io = Dispatchers.Unconfined
    ) }
    private val controls = SavedControls("p1", "TOUCHSCREEN", 1f)

    @After
    fun tearDown() = rig.close()

    private fun runGame(name: String = "Karateka.dsk") = runBlocking {
        drives.insert(D1, name, "Games/$name")
        display.disksChanged()
        boot.bootFromDrives()
        engine.calls.clear()
    }

    private fun saveState(model: OrbModel = OrbModel.GRAND) = GameBookmark(
        id = "b1",
        media = mapOf(D1 to SavedMedium("Gate.2mg", rig.userFile("Gate.2mg").also { drives.userHashes[it] = "hash-Gate.2mg" },
            hash = "hash-Gate.2mg", path = null)),
        modelId = model.storedId, speedPercent = 200, videoModeIndex = 2, videoShaderId = "crt",
        saveStatePath = File(tmp.root, "b1.state").path, bootDisk = "Gate.2mg"
    )

    @Test
    fun savingNeedsARunningGame() = runBlocking {
        assertEquals("The machine isn't running", saves.saveGame(controls).message)
    }

    @Test
    fun aSaveFlushesTheDisksThenWritesTheStateAndLists() = runBlocking {
        runGame()
        val result = saves.saveGame(controls)
        assertTrue(result.message, result is GameSaves.BookmarkResult.Created)
        assertEquals(listOf("flush", "saveState"), engine.calls)
        val saved = list.saved.single()
        assertEquals("Karateka.dsk", saved.media[D1]?.name)
        assertEquals("hash-Karateka.dsk", saved.media[D1]?.hash)
        assertFalse(saved.hidden)
        assertNull("an Orb Mark I save has no Grand ROM", saved.romChoice)
    }

    @Test
    fun aGrandSaveRecordsTheRomItRunsOn() = runBlocking {
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        rig.roms.grandRoms = setOf(OrbRom.ROM_A)
        runGame("Gate.2mg")
        saves.saveGame(controls)
        assertEquals(OrbRom.ROM_A.label, list.saved.single().romChoice)
    }

    /** A Grand started with empty drives runs no game, but still runs on a ROM. */
    @Test
    fun aGrandStartedWithNoGameRecordsTheRomItRunsOn() = runBlocking {
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        rig.roms.grandRoms = setOf(OrbRom.ROM_A)
        boot.bootFromDrives()
        drives.insert(D1, "Gate.2mg", "Games/Gate.2mg")
        display.disksChanged()
        assertNull(running.current)
        val result = saves.saveGame(controls)
        assertTrue(result.message, result is GameSaves.BookmarkResult.Created)
        assertEquals(OrbRom.ROM_A.label, list.saved.single().romChoice)
    }

    private fun wires() = engine.calls.filter { it.startsWith("wire") }

    /** The Grand's ports with the stick moved to PORT 1. */
    private val grandStickInPort1 = OrbModel.GRAND_PORTS.default.with(0, PortOccupant.Joystick(0))

    @Test
    fun aSaveRecordsWhatsInThePorts() = runBlocking {
        machineUi.update { it.switchedTo(OrbModel.GRAND).copy(pickedControlPorts = grandStickInPort1) }
        runGame("Gate.2mg")
        saves.saveGame(controls)
        assertEquals(listOf("joystick-1", "empty"), list.saved.single().controlPorts)
    }

    @Test
    fun aSaveOnAModelWithoutControlPortsRecordsNone() = runBlocking {
        runGame()
        saves.saveGame(controls)
        assertNull(list.saved.single().controlPorts)
    }

    @Test
    fun aSaveStatePutsBackWhatWasInThePorts() = runBlocking {
        saves.launch(saveState().copy(controlPorts = listOf("joystick-1", "empty")), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(grandStickInPort1, machineUi.current.controlPorts)
        assertEquals(listOf("wire [joystick-1, empty]"), wires())
    }

    @Test
    fun aSaveFromBeforeThePortsWereRecordedKeepsThoseInUse() = runBlocking {
        machineUi.update { it.copy(pickedControlPorts = grandStickInPort1) }
        saves.launch(saveState(), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(grandStickInPort1, machineUi.current.controlPorts)
        assertTrue(wires().isEmpty())
    }

    @Test
    fun aFailedStateWriteSaysWhyAndKeepsNothing() = runBlocking {
        runGame()
        engine.saveStateResult = SaveStateResult.NotWritten("disk full")
        assertEquals("Couldn't save the state: disk full", saves.saveGame(controls).message)
        assertTrue(list.saved.isEmpty())
    }

    @Test
    fun theSaveLimitIsKept() = runBlocking {
        runGame()
        repeat(GameSaves.MAX_BOOKMARKS) { list.saved += saveState() }
        assertTrue(saves.saveGame(controls) is GameSaves.BookmarkResult.Error)
    }

    @Test
    fun aSaveStateStartsItsDrivesOnItsModelWithItsSettings() = runBlocking {
        saves.launch(saveState(), allowRollback = false, confirmedMissing = emptyList())
        assertTrue(machine.alive)
        assertEquals(listOf(OrbModel.GRAND), rig.models)
        assertEquals("Gate.2mg", drives.fileName(D1))
        // Started with its drives as saved: no System disk step.
        assertEquals(0, rig.stepRuns)
        assertTrue("loadState" in engine.calls)
        assertEquals(200, machineUi.current.speedPercent)
        assertEquals(listOf("crt"), shader.restored)
        assertEquals(RunningGame(null, "Gate.2mg", null), running.current)
        assertEquals("a save from before the ROM was recorded starts on AUTO's", OrbRom.ROM_B, machine.romChoice)
        assertEquals(listOf("b1"), list.played)
        assertEquals("", dialog.current)
    }

    /** KEGS refuses a save state from another ROM: it must start on the ROM it was saved on. */
    @Test
    fun aSaveStateStartsOnTheGrandRomItWasMadeOn() = runBlocking {
        saves.launch(saveState().copy(romChoice = OrbRom.ROM_A.label), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(OrbRom.ROM_A, engine.lastStart?.romChoice)
        assertEquals(OrbRom.ROM_A, machine.romChoice)
    }

    /** A save made with no game running (only its disks) still starts on its ROM. */
    @Test
    fun aSaveStateWithNoGameStartsOnTheGrandRomItWasMadeOn() = runBlocking {
        saves.launch(saveState().copy(bootDisk = null, romChoice = OrbRom.ROM_A.label), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(OrbRom.ROM_A, engine.lastStart?.romChoice)
    }

    @Test
    fun aStateThatWontLoadStartsTheDiskAndSaysWhy() = runBlocking {
        engine.loadStateResult = SaveStateResult.Refused("made by a newer version")
        saves.launch(saveState(), allowRollback = false, confirmedMissing = emptyList())
        assertTrue(machine.alive)
        assertEquals(
            "The save state could not be loaded, so the disk started from the beginning. (made by a newer version)",
            dialog.current
        )
    }

    @Test
    fun theRomsStoppingTheLoadLeaveNoMachine() = runBlocking {
        rig.roms.canBoot = false
        saves.launch(saveState(), allowRollback = false, confirmedMissing = emptyList())
        assertFalse(machine.alive)
        assertTrue(list.played.isEmpty())
    }

    @Test
    fun theSessionIsKeptHiddenOrDeletedWithNoDisk() = runBlocking {
        runGame()
        saves.saveSession(controls)
        assertTrue(list.session!!.hidden)
        assertEquals("session-1", list.session!!.id)
        drives.eject(D1)
        running.update { null }
        display.disksChanged()
        saves.saveSession(controls)
        assertNull(list.session)
    }

    /** The Kit's cartridge waits in its port while the Orb runs: the Orb, with no disk, keeps no session. */
    @Test
    fun anotherFamilysDiskLeavesNoSession() = runBlocking {
        boot.bootFromDrives()
        list.session = saveState()
        drives.insert(KitSlots.CARTRIDGE.id, "Blocks.kit")
        display.disksChanged()
        saves.saveSession(controls)
        assertNull(list.session)
    }

    @Test
    fun autosaveOffSavesNoSession() = runBlocking {
        mode = SessionOnStart.OFF
        runGame()
        saves.saveSession(controls)
        assertTrue(engine.calls.isEmpty())
        assertNull(list.session)
    }

    @Test
    fun powerOffKeepsTheSessionThenStops() = runBlocking {
        assertFalse(saves.powerOff(controls))
        runGame()
        assertTrue(saves.powerOff(controls))
        assertFalse(machine.alive)
        assertTrue(list.session != null)
        assertEquals("Karateka.dsk", drives.fileName(D1))
    }

    @Test
    fun theSessionIsOfferedOnlyWithNothingRunning() = runBlocking {
        list.session = saveState()
        mode = SessionOnStart.RESUME_AT_ONCE
        saves.offerSession(OfferOccasion.POWERED_OFF)
        assertEquals(SessionOffer(list.session!!, atOnce = false), session.current.offer)
        saves.offerSession(OfferOccasion.APP_START)
        assertTrue(session.current.offer!!.atOnce)
        session.update { it.copy(offer = null) }
        runGame()
        saves.offerSession(OfferOccasion.APP_START)
        assertNull(session.current.offer)
    }

    @Test
    fun noOfferWhenAutosaveDoesntOffer() = runBlocking {
        list.session = saveState()
        mode = SessionOnStart.DONT_OFFER
        saves.offerSession(OfferOccasion.APP_START)
        assertEquals(0, list.lookedUp)
        assertNull(session.current.offer)
    }

    @Test
    fun aNewAutosaveSettingIsKeptAndOnlyContinueKeepsThePanel() = runBlocking {
        list.session = saveState()
        mode = SessionOnStart.RESUME_AT_ONCE
        saves.offerSession(OfferOccasion.APP_START)
        assertTrue(session.current.offer!!.atOnce)
        saves.setSessionOnStart(SessionOnStart.CONTINUE)
        assertEquals(SessionOnStart.CONTINUE, setting.mode)
        assertFalse("switching to CONTINUE shows the panel, not a resume", session.current.offer!!.atOnce)
        saves.setSessionOnStart(SessionOnStart.OFF)
        assertEquals(SessionOnStart.OFF, setting.mode)
        assertNull(session.current.offer)
        assertTrue("OFF leaves the session in the list", list.session != null)
    }

    @Test
    fun closingTheOfferLeavesTheSession() = runBlocking {
        list.session = saveState()
        saves.offerSession(OfferOccasion.POWERED_OFF)
        saves.closeSessionOffer()
        assertNull(session.current.offer)
        assertTrue(list.session != null)
    }

    private fun kitSave() = GameBookmark(
        id = "k",
        media = mapOf(KitSlots.CARTRIDGE.id to SavedMedium("Blocks.kit", rig.userFile("Blocks.kit").also { drives.userHashes[it] = "hash-Blocks.kit" }, hash = null, path = null)),
        modelId = KitModel.ONE.storedId, bootDisk = "Blocks.kit"
    )

    /** The Kit's ports with [device] in KIT PORT 1, the stick still in KIT PORT 2. */
    private fun kitWith(device: KitPortDevice) = KitModel.PORTS.default.with(0, PortOccupant.Device(device))

    @Test
    fun aSaveRecordsTheDeviceIn() = runBlocking {
        saves.launch(kitSave(), allowRollback = false, confirmedMissing = emptyList())
        machineUi.update { it.copy(pickedControlPorts = kitWith(KitPortDevice.DIALS)) }
        saves.saveGame(controls)
        assertEquals(listOf("kit-dials", "joystick-1"), list.saved.last().controlPorts)
    }

    @Test
    fun aKitStartsWithWhatsKeptInItsPorts() = runBlocking {
        machineUi.update { it.copy(pickedControlPorts = kitWith(KitPortDevice.MOUSE)) }
        saves.launch(kitSave(), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(kitWith(KitPortDevice.MOUSE), engine.lastStart?.settings?.controlPorts)
    }

    @Test
    fun aSaveLoadsWithWhatItHadInItsPorts() = runBlocking {
        saves.launch(kitSave().copy(controlPorts = listOf("joystick-1", "kit-mouse")), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(listOf("joystick-1", "kit-mouse"), machineUi.current.controlPorts?.stored)
        assertEquals(listOf("wire [joystick-1, kit-mouse]"), wires())
    }

    @Test
    fun aSaveWithItsPortsEmptyTakesOutWhatsIn() = runBlocking {
        machineUi.update { it.copy(pickedControlPorts = kitWith(KitPortDevice.MOUSE)) }
        saves.launch(kitSave().copy(controlPorts = listOf("empty", "empty")), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(listOf(PortOccupant.Empty, PortOccupant.Empty), machineUi.current.controlPorts?.occupants)
        assertEquals(listOf("wire [empty, empty]"), wires())
    }

    @Test
    fun portsTheMachineRefusesAreReported() = runBlocking {
        engine.wireTaken = false
        saves.launch(kitSave().copy(controlPorts = listOf("kit-dials", "joystick-1")), allowRollback = false, confirmedMissing = emptyList())
        assertTrue(rig.dialog.current, "The devices this save had in its kit ports couldn't be plugged back in." in rig.dialog.current)
    }

    @Test
    fun aSaveLoadsWithItsVideoMode() = runBlocking {
        saves.launch(kitSave().copy(videoModeIndex = KitVideoMode.LCD.index), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(KitVideoMode.LCD, machineUi.current.videoMode)
        assertEquals("the start's mode, then the save's", 2, engine.calls.count { it == "video" })
    }

    @Test
    fun aSavesVideoModeOfAnotherMachineIsLeftOut() = runBlocking {
        // Before each machine kept its own, a save recorded the app's one pick: an Orb's AMBER on a Kit.
        saves.launch(kitSave().copy(videoModeIndex = OrbVideoMode.AMBER.index), allowRollback = false, confirmedMissing = emptyList())
        assertEquals("the Kit's own mode stays", KitVideoMode.LCD, machineUi.current.videoMode)
        assertEquals("the start's mode alone: no Kit mode is AMBER's number", 1, engine.calls.count { it == "video" })
    }

    @Test
    fun aSaveOnAModelWithoutControlPortsKeepsThePick() = runBlocking {
        machineUi.update { it.copy(pickedControlPorts = kitWith(KitPortDevice.MOUSE)) }
        saves.launch(saveState(OrbModel.MARK_II), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(kitWith(KitPortDevice.MOUSE), machineUi.current.pickedControlPorts)
        assertTrue(wires().isEmpty())
    }

    @Test
    fun aSaveLoadsIntoTheDrivesOfTheModelItRunsOn() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        val cartridge = KitSlots.CARTRIDGE.id
        val kitSave = kitSave()
        assertEquals(SaveStateDisks.Check.Ready, saves.prepareLaunch(kitSave))
        saves.launch(kitSave, allowRollback = false, confirmedMissing = emptyList())
        assertEquals(KitModel.ONE, machineUi.current.model)
        assertEquals("Blocks.kit", drives.fileName(cartridge))
        // The Orb's disk waits in its drive.
        assertEquals("Karateka.dsk", drives.fileName(D1))
    }
}
