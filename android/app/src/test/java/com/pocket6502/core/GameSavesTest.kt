package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_1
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
    private val bridge = rig.bridge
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

    /** Saves' files in [tmp]; disk copies named after their working copies. */
    private val store = object : SaveStateStore {
        override fun saveStatePathFor(id: String) = File(tmp.root, "$id.state").path
        override fun thumbnailPathFor(id: String) = File(tmp.root, "$id.jpg").path
        override fun cachedDisk(drive: Int) = drives.workingCopy(drive)
        override fun storeDiskSnapshot(disk: File) = "hash-${disk.name}"
        override fun pruneDiskSnapshots() = Unit
        override fun sourceUri(drive: Int) = drives.disks[drive]?.uri
        override fun fileName(drive: Int) = drives.fileName(drive)
        override fun folderPath(drive: Int) = drives.folderPath(drive)
        override fun isWriteProtected(drive: Int) = drives.isWriteProtected(drive)
        override fun writeThumbnail(frame: IntArray?, path: String) = Unit
    }

    /** A save's disks go back into [drives]; every save has its disk copies. */
    private val stateDrives = object : SaveStateDrives {
        override fun hashOf(uri: String) = if (uri in drives.userFiles) "hash-${uri.substringAfterLast('/')}" else null
        override fun hasSnapshot(hash: String) = true
        override fun isSupported(fileName: String) = true
        override fun fileNameOf(uri: String) = uri.substringAfterLast('/')
        override fun eject(drive: Int) = drives.eject(drive)
        override fun mountFromSnapshot(
            hash: String, drive: Int, fileName: String, reachableUri: String?, userHash: String?, folderPath: String?
        ) = drives.insert(drive, fileName, folderPath)
        override fun mountFromUri(uri: String, drive: Int, fileName: String, folderPath: String?) =
            drives.insert(drive, fileName, folderPath)
        override fun writeBack(drive: Int): String? = null
        override fun setWriteProtected(drive: Int, on: Boolean) { drives.setWriteProtected(drive, on) }
    }

    private var mode = SessionOnStart.CONTINUE
    private val saves = GameSaves(
        machine, boot, rig.disks, ui, display, list, SaveStateCapture(store), SaveStateDisks(stateDrives),
        useModel = rig.useModel, sessionMode = { mode }, io = Dispatchers.Unconfined
    )
    private val controls = SavedControls("p1", "TOUCHSCREEN", 1f)

    @After
    fun tearDown() = rig.close()

    private fun runGame(name: String = "Karateka.dsk") = runBlocking {
        drives.insert(DRIVE_1, name, "Games/$name")
        display.disksChanged()
        boot.bootDrives(boot.gameFromDrives())
        bridge.calls.clear()
    }

    private fun saveState(model: AppleModel = AppleModel.IIGS) = GameBookmark(
        id = "b1", diskUri = rig.userFile("Gate.2mg"), diskName = "Gate.2mg",
        diskHash = "hash-Gate.2mg",
        appleModelId = model.nativeId, speedPercent = 200, videoModeIndex = 2,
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
        assertEquals(listOf("flush", "saveState"), bridge.calls)
        val saved = list.saved.single()
        assertEquals("Karateka.dsk", saved.diskName)
        assertEquals("hash-Karateka.dsk", saved.diskHash)
        assertFalse(saved.hidden)
    }

    @Test
    fun aFailedStateWriteSaysWhyAndKeepsNothing() = runBlocking {
        runGame()
        bridge.saveStateResult = SaveStateResult.NOT_WRITTEN
        bridge.lastError = "disk full"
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
        assertEquals("Gate.2mg", drives.fileName(DRIVE_1))
        // Started with its drives as saved: no System disk step.
        assertEquals(0, rig.systemDiskSteps)
        assertTrue("loadState" in bridge.calls)
        assertEquals(200, ui.current.speedPercent)
        assertEquals(RunningGame(null, "Gate.2mg", null), ui.current.runningGame)
        assertEquals(listOf("b1"), list.played)
        assertEquals("", ui.current.errorMsg)
    }

    @Test
    fun aStateThatWontLoadStartsTheDiskAndSaysWhy() = runBlocking {
        bridge.loadStateResult = SaveStateResult.REFUSED
        bridge.lastError = "made by a newer version"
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
        drives.eject(DRIVE_1)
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
        assertTrue(bridge.calls.isEmpty())
        assertNull(list.session)
    }

    @Test
    fun powerOffKeepsTheSessionThenStops() = runBlocking {
        assertFalse(saves.powerOff(controls))
        runGame()
        assertTrue(saves.powerOff(controls))
        assertFalse(machine.alive)
        assertTrue(list.session != null)
        assertEquals("Karateka.dsk", drives.fileName(DRIVE_1))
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
}
