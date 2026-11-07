package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_1
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_2
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_HD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveDisplayTest {
    private val drives = FakeDrives()
    private val ui = UiFeedback(EmulatorUiState())
    private var running = false
    private val display = DriveDisplay(drives, ui) { running }

    @Test
    fun showsTheDiskInEachDrive() {
        drives.insert(DRIVE_1, "Karateka.dsk", "Games/Karateka.dsk")
        drives.insert(DRIVE_HD, "Total Replay.hdv")
        display.disksChanged()
        assertEquals("Karateka.dsk", ui.current.currentDiskPath)
        assertNull(ui.current.currentDisk2Path)
        assertEquals("Total Replay.hdv", ui.current.diskIn(DRIVE_HD))
        assertEquals(mapOf(DRIVE_1 to "Games/Karateka.dsk"), ui.current.driveFolderPaths)
    }

    @Test
    fun withNothingRunningTheDrivesShowTheirKeptWriteProtect() {
        drives.insert(DRIVE_2, "Data.dsk")
        drives.setWriteProtected(DRIVE_2, true)
        display.disksChanged()
        assertFalse(ui.current.diskActivity.drive1Protected)
        assertTrue(ui.current.diskActivity.drive2Protected)
    }

    @Test
    fun aRunningMachineLeavesWriteProtectToItsPoll() {
        drives.insert(DRIVE_1, "Data.dsk")
        drives.setWriteProtected(DRIVE_1, true)
        running = true
        display.disksChanged()
        assertFalse(ui.current.diskActivity.drive1Protected)
        display.showWriteProtect(DRIVE_1, true)
        assertTrue(ui.current.diskActivity.drive1Protected)
    }
}
