package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.RunningGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SaveStateCaptureTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private inner class FakeStore : SaveStateStore {
        val disks = mutableMapOf<Int, File>()
        var snapshotFails = false
        var pruned = false
        override fun saveStatePathFor(id: String) = File(tmp.root, "$id.aws.yaml").path
        override fun thumbnailPathFor(id: String) = File(tmp.root, "$id.jpg").path
        override fun cachedDisk(drive: Int) = disks[drive]
        override fun storeDiskSnapshot(disk: File): String {
            if (snapshotFails) error("no space")
            return "hash-" + disk.name
        }
        override fun pruneDiskSnapshots() { pruned = true }
        override fun sourceUri(drive: Int) = disks[drive]?.let { "content://games/${it.name}" }
        override fun fileName(drive: Int) = disks[drive]?.name
        override fun folderPath(drive: Int) = disks[drive]?.let { "Games/${it.name}" }
        val protectedDrives = mutableSetOf<Int>()
        override fun isWriteProtected(drive: Int) = drive in protectedDrives
        override fun writeThumbnail(frame: IntArray?, path: String) { File(path).writeText("jpg") }
    }

    private val store = FakeStore()
    private val capture = SaveStateCapture(store)
    private val settings = SavedSettings(3, 1, "crt", 200, 40, 60, true)
    private val controls = SavedControls("p1", "TOUCHSCREEN", 0.8f)

    private fun stateWritten(id: String) = File(store.saveStatePathFor(id)).apply { writeText("state") }

    @Test
    fun aSaveRecordsTheDrivesSettingsAndGame() {
        store.disks[DiskSlotManager.DRIVE_1] = tmp.newFile("Bandits.dsk")
        store.disks[DiskSlotManager.DRIVE_HD] = tmp.newFile("Nox.hdv")
        stateWritten("a")
        val game = RunningGame("Nox Archaist", "Nox.hdv", "Games/Nox.hdv", setOf("Nox.hdv"))
        val r = capture.finish("a", null, game, settings, controls, hidden = false, now = 42L)
        val b = (r as SaveStateCapture.Result.Saved).bookmark
        assertEquals("Bandits.dsk", b.diskName)
        assertEquals("hash-Bandits.dsk", b.diskHash)
        assertEquals("Nox.hdv", b.hdName)
        assertEquals("Games/Nox.hdv", b.hdPath)
        assertEquals(null, b.disk2Name)
        assertEquals("Nox Archaist", b.gameTitle)
        assertEquals(200, b.speedPercent)
        assertEquals("crt", b.videoShaderId)
        assertEquals("TOUCHSCREEN", b.inputMode)
        assertEquals(null, b.fullReturnMode)
        assertEquals(42L, b.createdAt)
        assertFalse(b.hidden)
        assertFalse(b.diskWriteProtected)
        assertFalse(b.disk2WriteProtected)
    }

    @Test
    fun aSaveRecordsWriteProtectPerDrive() {
        store.disks[DiskSlotManager.DRIVE_1] = tmp.newFile("Ultima V.dsk")
        store.disks[DiskSlotManager.DRIVE_2] = tmp.newFile("Ultima V Britannia.dsk")
        store.protectedDrives += DiskSlotManager.DRIVE_2
        stateWritten("w")
        val b = (capture.finish("w", null, null, settings, controls, hidden = false) as SaveStateCapture.Result.Saved).bookmark
        assertFalse(b.diskWriteProtected)
        assertTrue(b.disk2WriteProtected)
    }

    @Test
    fun aSaveWithTheKeyboardPulledDownRecordsWhereItGoesBack() {
        store.disks[DiskSlotManager.DRIVE_1] = tmp.newFile("Ultima V.dsk")
        stateWritten("u")
        val pulledDown = SavedControls("p1", "FULL_KEYBOARD", 0.8f, fullReturnMode = "TOUCHSCREEN")
        val r = capture.finish("u", null, null, settings, pulledDown, hidden = false, now = 7L)
        val b = (r as SaveStateCapture.Result.Saved).bookmark
        assertEquals("FULL_KEYBOARD", b.inputMode)
        assertEquals("TOUCHSCREEN", b.fullReturnMode)
        assertEquals("p1", b.profileId)
    }

    @Test
    fun aGameRunningFromMemoryWithNoDiskCanStillBeSaved() {
        // Start Bandits, eject the disk, then save (what RESUME? showed).
        stateWritten("b")
        val game = RunningGame("Bandits", "Bandits.dsk", null, setOf("Bandits.dsk"))
        val b = (capture.finish("b", null, game, settings, controls, hidden = true) as SaveStateCapture.Result.Saved).bookmark
        assertEquals("", b.diskName)
        assertTrue(b.noDisksInDrives)
        assertTrue(b.hidden)
    }

    @Test
    fun noDiskAndNoGameIsNothingToSaveAndLeavesNoFiles() {
        stateWritten("c")
        val r = capture.finish("c", null, null, settings, controls, hidden = false)
        assertEquals("No disk loaded", (r as SaveStateCapture.Result.Failed).message)
        assertFalse(File(store.saveStatePathFor("c")).exists())
        assertFalse(File(store.thumbnailPathFor("c")).exists())
    }

    @Test
    fun aDiskCopyThatFailsLeavesNoFilesAndPrunesCopies() {
        store.disks[DiskSlotManager.DRIVE_1] = tmp.newFile("Karateka.dsk")
        store.snapshotFails = true
        stateWritten("d")
        val r = capture.finish("d", null, null, settings, controls, hidden = false)
        assertEquals("Could not save the disk: no space", (r as SaveStateCapture.Result.Failed).message)
        assertFalse(File(store.saveStatePathFor("d")).exists())
        assertFalse(File(store.thumbnailPathFor("d")).exists())
        assertTrue(store.pruned)
    }
}
