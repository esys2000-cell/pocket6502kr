package com.pocket6502.core

import com.pocket6502.disk.SavedMedium
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.RunningGame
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
import java.io.File

class GameSavesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val rig = MachineRig()
    private val engine = rig.engine
    private val machine = rig.machine
    private val drives = rig.drives
    private val ui = rig.ui
    private val display = rig.display
    private val boot = rig.boot

    /** The save list in memory. */
    private val list = object : SaveList {
        val saved = mutableListOf<GameBookmark>()
        var session: GameBookmark? = null
        val played = mutableListOf<String>()
        var lookedUp = 0
        override fun count() = saved.size
        override fun save(bookmark: GameBookmark) { saved += bookmark }
        override fun markPlayed(id: String) { played += id }
        override fun newSessionId() = "session-1"
        override fun session(): GameBookmark? { lookedUp++; return session }
        override fun replaceSession(session: GameBookmark) { this.session = session }
        override fun deleteSession() { session = null }
    }

    private val files by lazy { FakeSaveFiles(tmp.root).apply { copies += "hash-Gate.2mg" } }

    private val setting = object : SessionSetting { override var mode = SessionOnStart.CONTINUE }
    /** GAME → AUTOSAVE SESSION as the screen shows it. */
    private var mode: SessionOnStart
        get() = ui.current.sessionOnStart
        set(value) { ui.update { it.copy(sessionOnStart = value) } }
    private val saves by lazy { GameSaves(
        machine, boot, rig.disks, ui, display, list, SaveStateCapture(drives, files), SaveStateDisks(drives, files),
        models = AppleModel.CATALOG, roms = AppleRoms.catalog, useModel = rig.useModel, sessionSetting = setting, io = Dispatchers.Unconfined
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

    private fun saveState(model: AppleModel = AppleModel.IIGS) = GameBookmark(
        id = "b1",
        media = listOf(SavedMedium(D1, "Gate.2mg", rig.userFile("Gate.2mg").also { drives.userHashes[it] = "hash-Gate.2mg" },
            hash = "hash-Gate.2mg", path = null)),
        modelId = model.nativeId, speedPercent = 200, videoModeIndex = 2,
        saveStatePath = File(tmp.root, "b1.state").path, bootDisk = "Gate.2mg"
    )

    @Test
    fun savingNeedsARunningGame() = runBlocking {
        assertEquals("Emulator not running", saves.saveGame(controls).message)
    }

    @Test
    fun aSaveFlushesTheDisksThenWritesTheStateAndLists() = runBlocking {
        runGame()
        val result = saves.saveGame(controls)
        assertTrue(result.message, result is GameSaves.BookmarkResult.Created)
        assertEquals(listOf("flush", "saveState"), engine.calls)
        val saved = list.saved.single()
        assertEquals("Karateka.dsk", saved.medium(D1)?.name)
        assertEquals("hash-Karateka.dsk", saved.medium(D1)?.hash)
        assertFalse(saved.hidden)
        assertNull("an Apple II save has no IIgs ROM", saved.romChoice)
    }

    @Test
    fun aIigsSaveRecordsTheRomItRunsOn() = runBlocking {
        ui.update { it.copy(model = AppleModel.IIGS) }
        rig.roms.iigsRoms = setOf(IigsRom.ROM_01)
        runGame("Gate.2mg")
        saves.saveGame(controls)
        assertEquals(IigsRom.ROM_01.label, list.saved.single().romChoice)
    }

    /** An IIgs started with empty drives runs no game, but still runs on a ROM. */
    @Test
    fun aIigsStartedWithNoGameRecordsTheRomItRunsOn() = runBlocking {
        ui.update { it.copy(model = AppleModel.IIGS) }
        rig.roms.iigsRoms = setOf(IigsRom.ROM_01)
        boot.bootFromDrives()
        drives.insert(D1, "Gate.2mg", "Games/Gate.2mg")
        display.disksChanged()
        assertNull(ui.current.runningGame)
        val result = saves.saveGame(controls)
        assertTrue(result.message, result is GameSaves.BookmarkResult.Created)
        assertEquals(IigsRom.ROM_01.label, list.saved.single().romChoice)
    }

    @Test
    fun aFailedStateWriteSaysWhyAndKeepsNothing() = runBlocking {
        runGame()
        engine.saveStateResult = SaveStateResult.NOT_WRITTEN
        engine.errorText = "disk full"
        assertEquals("Couldn't save the state: disk full", saves.saveGame(controls).message)
        assertTrue(list.saved.isEmpty())
    }

    @Test
    fun theSaveLimitIsKept() = runBlocking {
        runGame()
        repeat(Pocket6502Constants.MAX_BOOKMARKS) { list.saved += saveState() }
        assertTrue(saves.saveGame(controls) is GameSaves.BookmarkResult.Error)
    }

    @Test
    fun aSaveStateStartsItsDrivesOnItsModelWithItsSettings() = runBlocking {
        saves.launch(saveState(), allowRollback = false, confirmedMissing = emptyList())
        assertTrue(machine.alive)
        assertEquals(listOf(AppleModel.IIGS), rig.models)
        assertEquals("Gate.2mg", drives.fileName(D1))
        // Started with its drives as saved: no System disk step.
        assertEquals(0, rig.systemDiskSteps)
        assertTrue("loadState" in engine.calls)
        assertEquals(200, ui.current.speedPercent)
        assertEquals(RunningGame(null, "Gate.2mg", null), ui.current.runningGame)
        assertEquals("a save from before the ROM was recorded starts on AUTO's", IigsRom.ROM_03, machine.romChoice)
        assertEquals(listOf("b1"), list.played)
        assertEquals("", ui.current.errorMsg)
    }

    /** KEGS refuses a save state from another ROM: it must start on the ROM it was saved on. */
    @Test
    fun aSaveStateStartsOnTheIigsRomItWasMadeOn() = runBlocking {
        saves.launch(saveState().copy(romChoice = IigsRom.ROM_01.label), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(IigsRom.ROM_01, engine.initIigsRom)
        assertEquals(IigsRom.ROM_01, machine.romChoice)
    }

    /** A save made with no game running (only its disks) still starts on its ROM. */
    @Test
    fun aSaveStateWithNoGameStartsOnTheIigsRomItWasMadeOn() = runBlocking {
        saves.launch(saveState().copy(bootDisk = null, romChoice = IigsRom.ROM_01.label), allowRollback = false, confirmedMissing = emptyList())
        assertEquals(IigsRom.ROM_01, engine.initIigsRom)
    }

    @Test
    fun aStateThatWontLoadStartsTheDiskAndSaysWhy() = runBlocking {
        engine.loadStateResult = SaveStateResult.REFUSED
        engine.errorText = "made by a newer version"
        saves.launch(saveState(), allowRollback = false, confirmedMissing = emptyList())
        assertTrue(machine.alive)
        assertEquals(
            "The save state could not be loaded, so the disk started from the beginning. (made by a newer version)",
            ui.current.errorMsg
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
        ui.update { it.copy(runningGame = null) }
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
        assertEquals(SessionOffer(list.session!!, atOnce = false), ui.current.sessionOffer)
        saves.offerSession(OfferOccasion.APP_START)
        assertTrue(ui.current.sessionOffer!!.atOnce)
        ui.update { it.copy(sessionOffer = null) }
        runGame()
        saves.offerSession(OfferOccasion.APP_START)
        assertNull(ui.current.sessionOffer)
    }

    @Test
    fun noOfferWhenAutosaveDoesntOffer() = runBlocking {
        list.session = saveState()
        mode = SessionOnStart.DONT_OFFER
        saves.offerSession(OfferOccasion.APP_START)
        assertEquals(0, list.lookedUp)
        assertNull(ui.current.sessionOffer)
    }

    @Test
    fun aNewAutosaveSettingIsKeptAndOnlyContinueKeepsThePanel() = runBlocking {
        list.session = saveState()
        mode = SessionOnStart.RESUME_AT_ONCE
        saves.offerSession(OfferOccasion.APP_START)
        assertTrue(ui.current.sessionOffer!!.atOnce)
        saves.setSessionOnStart(SessionOnStart.CONTINUE)
        assertEquals(SessionOnStart.CONTINUE, setting.mode)
        assertFalse("switching to CONTINUE shows the panel, not a resume", ui.current.sessionOffer!!.atOnce)
        saves.setSessionOnStart(SessionOnStart.OFF)
        assertEquals(SessionOnStart.OFF, setting.mode)
        assertNull(ui.current.sessionOffer)
        assertTrue("OFF leaves the session in the list", list.session != null)
    }

    @Test
    fun closingTheOfferLeavesTheSession() = runBlocking {
        list.session = saveState()
        saves.offerSession(OfferOccasion.POWERED_OFF)
        saves.closeSessionOffer()
        assertNull(ui.current.sessionOffer)
        assertTrue(list.session != null)
    }
}
