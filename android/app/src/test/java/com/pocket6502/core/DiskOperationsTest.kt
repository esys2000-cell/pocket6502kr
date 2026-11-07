package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_1
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_2
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_HD
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiskOperationsTest {
    private val rig = MachineRig()
    private val bridge = rig.bridge
    private val machine = rig.machine
    private val drives = rig.drives
    private val ui = rig.ui
    private val disks = rig.disks

    @After
    fun tearDown() = rig.close()

    private fun startMachine() = runBlocking {
        machine.start(MachineConfig(
            diskPath = null, disk2Path = null, hdPath = null, modelId = AppleModel.IIE_ENHANCED.nativeId,
            romDirectory = null, videoModeIndex = 0, speedPercent = 100, speakerVolumePercent = 50,
            mockingboardVolumePercent = 50, audioMuted = false
        ))
        bridge.calls.clear()
    }

    private fun userFile(name: String) = rig.userFile(name)

    @Test
    fun aSwapReadsTheNewDiskBeforeTakingTheOldOneOut() = runBlocking {
        startMachine()
        drives.insert(DRIVE_1, "Side A.dsk")
        assertTrue(disks.insert(userFile("Side B.dsk"), null, DRIVE_1, "Games/Side B.dsk"))
        assertEquals(listOf("stage 1 Side B.dsk", "writeBack 1", "mount 1 Side B.dsk"), drives.log)
        assertEquals(listOf("eject 1", "insert 1"), bridge.calls)
        assertEquals("Side B.dsk", ui.current.currentDiskPath)
        assertEquals("Games/Side B.dsk", drives.folderPath(DRIVE_1))
    }

    @Test
    fun aDiskAlreadyInTheOtherDriveMovesOverWithWhatTheGameWroteToIt() = runBlocking {
        startMachine()
        val game = userFile("Game.po")
        drives.insert(DRIVE_1, "System.po")
        drives.insert(DRIVE_2, "Game.po")
        assertTrue(disks.insert(game, null, DRIVE_1, null))
        // D2's copy is saved before the file is read again, so D1's copy has its writes.
        assertEquals(
            listOf("writeBack 2", "eject 2", "stage 1 Game.po", "writeBack 1", "mount 1 Game.po"),
            drives.log
        )
        assertEquals(listOf("eject 2", "eject 1", "insert 1"), bridge.calls)
        assertEquals("Game.po", drives.fileName(DRIVE_1))
        assertFalse(drives.hasDisk(DRIVE_2))
    }

    @Test
    fun aDiskGoneFromTheFolderLeavesTheDriveAsItWas() = runBlocking {
        drives.insert(DRIVE_1, "Side A.dsk")
        assertFalse(disks.insert("content://games/Gone.dsk", null, DRIVE_1, null))
        assertEquals("Side A.dsk", drives.fileName(DRIVE_1))
        assertTrue(drives.log.isEmpty())
        assertTrue(ui.current.errorMsg.startsWith("Gone.dsk isn't in the folder any more."))
    }

    @Test
    fun anUnsupportedOrOversizedFileIsRefused() = runBlocking {
        assertFalse(disks.insert(userFile("notes.txt"), null, DRIVE_1, null))
        val huge = userFile("Huge.dsk").also { drives.tooLarge += it }
        assertFalse(disks.insert(huge, null, DRIVE_1, null))
        assertEquals("Unsupported: notes.txt\nHuge.dsk is too large to be an Apple II disk (over 40 MB).", ui.current.errorMsg)
        assertFalse(drives.hasDisk(DRIVE_1))
    }

    @Test
    fun aHardDiskWaitsForItsRoms() = runBlocking {
        val rom = rig.roms.missingOne()
        assertFalse(disks.insert(userFile("Total Replay.hdv"), null, DRIVE_HD, null))
        assertTrue(drives.log.isEmpty())
        assertEquals(listOf("Hard-disk support requires: ${rom.spec.canonicalName}"), rig.roms.setups)
    }

    @Test
    fun theMachineRefusingTheDiskTakesItOutAndSaysWhy() = runBlocking {
        startMachine()
        bridge.insertResult = -2
        bridge.lastError = "no free drive"
        assertFalse(disks.insert(userFile("Game.po"), null, DRIVE_2, null))
        assertFalse(drives.hasDisk(DRIVE_2))
        assertEquals("Couldn't put Game.po in the drive: no free drive.", ui.current.errorMsg)
    }

    @Test
    fun ejectSavesTheDiskThenTakesItOut() = runBlocking {
        startMachine()
        drives.insert(DRIVE_2, "Data.dsk")
        drives.writeBackResults[DRIVE_2] = DiskSlotManager.WriteBackResult.Failed("Data.dsk", "read-only folder")
        disks.eject(DRIVE_2)
        assertEquals(listOf("eject 2"), bridge.calls)
        assertEquals(listOf("writeBack 2", "eject 2"), drives.log)
        assertEquals("Couldn't save changes to Data.dsk: read-only folder", ui.current.errorMsg)
    }

    @Test
    fun aZippedIigsDiskStaysWriteProtected() = runBlocking {
        startMachine()
        drives.insert(DRIVE_1, "Game.2mg.zip")
        drives.setWriteProtected(DRIVE_1, true)
        bridge.writeProtectResult = KegsBridge.PACKED_DISK
        disks.setWriteProtect(DRIVE_1, false)
        assertTrue(drives.isWriteProtected(DRIVE_1))
        assertTrue(ui.current.diskActivity.drive1Protected)
        assertTrue(ui.current.errorMsg.startsWith("This disk is zipped."))
    }

    @Test
    fun aNibOnTheIigsStaysWriteProtectedAndSaysWhyNotThatItIsZipped() = runBlocking {
        startMachine()
        drives.insert(DRIVE_1, "Game.nib")
        drives.setWriteProtected(DRIVE_1, true)
        bridge.writeProtectResult = KegsBridge.NIB_READ_ONLY
        disks.setWriteProtect(DRIVE_1, false)
        assertTrue(drives.isWriteProtected(DRIVE_1))
        assertTrue(ui.current.diskActivity.drive1Protected)
        assertTrue(ui.current.errorMsg.startsWith("The IIgs emulator can only read .nib disks"))
    }

    @Test
    fun aFileTheIigsCantWriteStaysWriteProtected() = runBlocking {
        startMachine()
        drives.insert(DRIVE_2, "Game.dsk")
        drives.setWriteProtected(DRIVE_2, true)
        bridge.writeProtectResult = KegsBridge.READ_ONLY_FILE
        disks.setWriteProtect(DRIVE_2, false)
        assertTrue(drives.isWriteProtected(DRIVE_2))
        assertTrue(ui.current.errorMsg.startsWith("The IIgs emulator can't write to this disk's file"))
    }

    @Test
    fun writeProtectIsKeptWithTheDiskWithNothingRunning() = runBlocking {
        drives.insert(DRIVE_2, "Data.dsk")
        disks.setWriteProtect(DRIVE_2, true)
        assertTrue(drives.isWriteProtected(DRIVE_2))
        assertTrue(ui.current.diskActivity.drive2Protected)
        assertTrue(bridge.calls.isEmpty())
    }

    @Test
    fun writeBackAllFlushesTheMachineFirst() = runBlocking {
        startMachine()
        disks.writeBackAll()
        assertEquals(listOf("flush"), bridge.calls)
        assertEquals(listOf("writeBack 1", "writeBack 2", "writeBack 7"), drives.log)
    }
}
