package com.pocket6502.core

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
        drives.insert(D1, "Karateka.dsk", "Games/Karateka.dsk")
        drives.insert(HD, "Total Replay.hdv")
        display.disksChanged()
        assertEquals("Karateka.dsk", ui.current.currentDiskPath)
        assertNull(ui.current.currentDisk2Path)
        assertEquals("Total Replay.hdv", ui.current.diskIn(HD))
        assertEquals(mapOf(D1 to "Games/Karateka.dsk"), ui.current.driveFolderPaths)
    }

    @Test
    fun withNothingRunningTheDrivesShowTheirKeptWriteProtect() {
        drives.insert(D2, "Data.dsk")
        drives.setWriteProtected(D2, true)
        display.disksChanged()
        assertFalse(ui.current.diskActivity.isProtected(D1))
        assertTrue(ui.current.diskActivity.isProtected(D2))
    }

    @Test
    fun aRunningMachineLeavesWriteProtectToItsPoll() {
        drives.insert(D1, "Data.dsk")
        drives.setWriteProtected(D1, true)
        running = true
        display.disksChanged()
        assertFalse(ui.current.diskActivity.isProtected(D1))
        display.showWriteProtect(D1, true)
        assertTrue(ui.current.diskActivity.isProtected(D1))
    }
}
