package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.D2
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.WriteProtectResult
import com.rainbowdev.pocket.core.engineStart
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking

class DiskOperationsTest {
    private val rig = DiskRig()
    private val engine = rig.engine
    private val machine = rig.machine
    private val drives = rig.drives
    private val drivesUi = rig.drivesUi
    private val dialog = rig.dialog
    private val disks = rig.disks

    @After
    fun tearDown() = rig.close()

    private fun startMachine() = runBlocking {
        machine.start(engineStart(OrbModel.MARK_III_PLUS))
        engine.calls.clear()
    }

    private fun userFile(name: String) = rig.userFile(name)

    @Test
    fun aSwapReadsTheNewDiskBeforeTakingTheOldOneOut() = runBlocking {
        startMachine()
        drives.insert(D1, "Side A.dsk")
        assertTrue(disks.insert(userFile("Side B.dsk"), null, D1, "Games/Side B.dsk"))
        assertEquals(listOf("stage 1 Side B.dsk", "writeBack 1", "mount 1 Side B.dsk"), drives.log)
        assertEquals(listOf("eject 1", "insert 1"), engine.calls)
        assertEquals("Side B.dsk", drivesUi.current.diskIn(D1))
        assertEquals("Games/Side B.dsk", drives.folderPath(D1))
    }

    @Test
    fun aDiskAlreadyInTheOtherDriveMovesOverWithWhatTheGameWroteToIt() = runBlocking {
        startMachine()
        val game = userFile("Game.po")
        drives.insert(D1, "System.po")
        drives.insert(D2, "Game.po")
        assertTrue(disks.insert(game, null, D1, null))
        // D2's copy is saved before the file is read again, so D1's copy has its writes.
        assertEquals(
            listOf("writeBack 2", "eject 2", "stage 1 Game.po", "writeBack 1", "mount 1 Game.po"),
            drives.log
        )
        assertEquals(listOf("eject 2", "eject 1", "insert 1"), engine.calls)
        assertEquals("Game.po", drives.fileName(D1))
        assertFalse(drives.hasDisk(D2))
    }

    @Test
    fun aDiskGoneFromTheFolderLeavesTheDriveAsItWas() = runBlocking {
        drives.insert(D1, "Side A.dsk")
        assertFalse(disks.insert("content://games/Gone.dsk", null, D1, null))
        assertEquals("Side A.dsk", drives.fileName(D1))
        assertTrue(drives.log.isEmpty())
        assertTrue(dialog.current.startsWith("Gone.dsk isn't in the folder any more."))
    }

    @Test
    fun anUnsupportedOrOversizedFileIsRefused() = runBlocking {
        assertFalse(disks.insert(userFile("notes.txt"), null, D1, null))
        val huge = userFile("Huge.dsk").also { drives.tooLarge += it }
        assertFalse(disks.insert(huge, null, D1, null))
        assertEquals("This drive can't use notes.txt.\nHuge.dsk is too large for the D1 drive (over 40 MB).", dialog.current)
        assertFalse(drives.hasDisk(D1))
    }

    /** A file another drive takes isn't this one's. */
    @Test
    fun aDriveRefusesAFileItDoesntTake() = runBlocking {
        assertFalse(disks.insert(userFile("Blocks.crt"), null, D1, null))
        assertEquals("This drive can't use Blocks.crt.", dialog.current)
        assertFalse(drives.hasDisk(D1))
    }

    /** A zip goes in the drives that take the disk inside it, and no other. */
    @Test
    fun aZipGoesInTheDriveOfItsDisk() = runBlocking {
        val game = userFile("Game.zip").also { drives.zipDisks[it] = "Game.dsk" }
        assertFalse(disks.insert(userFile("Docs.zip"), null, D1, null))
        assertFalse(disks.insert(game, null, HD, null))
        assertEquals("This drive can't use Docs.zip.\nThis drive can't use Game.zip.", dialog.current)
        assertTrue(disks.insert(game, null, D1, null))
        assertEquals("Game.zip", drives.fileName(D1))
        assertFalse(drives.hasDisk(HD))
    }

    @Test
    fun aHardDiskWaitsForItsRoms() = runBlocking {
        val rom = rig.roms.missingOne()
        assertFalse(disks.insert(userFile("Total Replay.hdv"), null, HD, null))
        assertTrue(drives.log.isEmpty())
        assertEquals(listOf("The HD drive requires: $rom"), rig.roms.setups)
    }

    @Test
    fun aFloppyNeedsNoFirmwareCheck() = runBlocking {
        rig.roms.missingOne()
        assertTrue(disks.insert(userFile("Game.dsk"), null, D1, null))
        assertTrue(rig.roms.setups.isEmpty())
    }

    @Test
    fun theMachineRefusingTheDiskTakesItOutAndSaysWhy() = runBlocking {
        startMachine()
        engine.insertResult = -2
        engine.errorText = "no free drive"
        assertFalse(disks.insert(userFile("Game.po"), null, D2, null))
        assertFalse(drives.hasDisk(D2))
        assertEquals("Couldn't put Game.po in D2: no free drive.", dialog.current)
    }

    @Test
    fun aReasonThatIsItsOwnSentenceEndsWithOneFullStop() = runBlocking {
        startMachine()
        engine.insertResult = -1
        engine.errorText = "The machine stopped."
        assertFalse(disks.insert(userFile("Game.po"), null, D2, null))
        assertEquals("Couldn't put Game.po in D2: The machine stopped.", dialog.current)
    }

    @Test
    fun ejectSavesTheDiskThenTakesItOut() = runBlocking {
        startMachine()
        drives.insert(D2, "Data.dsk")
        drives.writeBackResults[D2] = WriteBackResult.Failed("Data.dsk", "read-only folder")
        disks.eject(D2)
        assertEquals(listOf("eject 2"), engine.calls)
        assertEquals(listOf("writeBack 2", "eject 2"), drives.log)
        assertEquals("Couldn't save changes to Data.dsk: read-only folder", dialog.current)
    }

    @Test
    fun anotherFamilysDriveIsEmptiedWithoutAskingTheRunningMachine() = runBlocking {
        DiskRig(slots = OrbSlots.ALL + KitSlots.ALL).use { twoFamilies ->
            twoFamilies.machine.start(engineStart(OrbModel.MARK_III_PLUS))
            twoFamilies.engine.calls.clear()
            twoFamilies.drives.insert(KitSlots.CARTRIDGE.id, "Lode Runner.kit")
            twoFamilies.disks.eject(KitSlots.CARTRIDGE.id)
            assertFalse(twoFamilies.drives.hasDisk(KitSlots.CARTRIDGE.id))
            assertEquals("the Orb has no cartridge port to be told of", emptyList<String>(), twoFamilies.engine.calls)
        }
    }

    @Test
    fun aDiskTheEngineKeepsProtectedStaysProtectedAndSaysWhy() = runBlocking {
        startMachine()
        drives.insert(D1, "Game.2mg.zip")
        drives.setWriteProtected(D1, true)
        engine.writeProtectResult = WriteProtectResult.StaysOn("This disk is zipped.")
        disks.setWriteProtect(D1, false)
        assertTrue(drives.isWriteProtected(D1))
        assertTrue(drivesUi.current.diskActivity.isProtected(D1))
        assertEquals("This disk is zipped.", dialog.current)
    }

    @Test
    fun writeProtectIsKeptWithTheDiskWithNothingRunning() = runBlocking {
        drives.insert(D2, "Data.dsk")
        disks.setWriteProtect(D2, true)
        assertTrue(drives.isWriteProtected(D2))
        assertTrue(drivesUi.current.diskActivity.isProtected(D2))
        assertTrue(engine.calls.isEmpty())
    }

    @Test
    fun writeBackAllFlushesTheMachineFirst() = runBlocking {
        startMachine()
        disks.writeBackAll()
        assertEquals(listOf("flush"), engine.calls)
        assertEquals(listOf("writeBack 1", "writeBack 2", "writeBack 7", "writeBack 8", "writeBack 10"), drives.log)
    }
}
