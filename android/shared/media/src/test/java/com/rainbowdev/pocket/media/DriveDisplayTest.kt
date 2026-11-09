package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.D2
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.ScreenPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveDisplayTest {
    private val drives = FakeDrives()
    private val drivesUi = ScreenPart.of(DrivesUi())
    private var running = false
    private val display = DriveDisplay(drives, drivesUi) { running }

    @Test
    fun showsTheDiskInEachDrive() {
        drives.insert(D1, "Karateka.dsk", "Games/Karateka.dsk")
        drives.insert(HD, "Total Replay.hdv")
        display.disksChanged()
        assertEquals("Karateka.dsk", drivesUi.current.diskIn(D1))
        assertNull(drivesUi.current.diskIn(D2))
        assertEquals("Total Replay.hdv", drivesUi.current.diskIn(HD))
        assertEquals(mapOf(D1 to "Games/Karateka.dsk"), drivesUi.current.driveFolderPaths)
    }

    @Test
    fun withNothingRunningTheDrivesShowTheirKeptWriteProtect() {
        drives.insert(D2, "Data.dsk")
        drives.setWriteProtected(D2, true)
        display.disksChanged()
        assertFalse(drivesUi.current.diskActivity.isProtected(D1))
        assertTrue(drivesUi.current.diskActivity.isProtected(D2))
    }

    @Test
    fun aRunningMachineLeavesWriteProtectToItsPoll() {
        drives.insert(D1, "Data.dsk")
        drives.setWriteProtected(D1, true)
        running = true
        display.disksChanged()
        assertFalse(drivesUi.current.diskActivity.isProtected(D1))
        display.showWriteProtect(D1, true)
        assertTrue(drivesUi.current.diskActivity.isProtected(D1))
    }
}
