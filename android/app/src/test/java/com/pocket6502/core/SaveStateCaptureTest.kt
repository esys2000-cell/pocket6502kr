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

    private val drives = FakeDrives()
    private val files by lazy { FakeSaveFiles(tmp.root) }
    private val capture by lazy { SaveStateCapture(drives, files) }

    /** [file] (a real file in [tmp]) is the working copy in [drive]. */
    private fun inDrive(drive: Int, file: File) {
        drives.insert(drive, file.name, "Games/${file.name}")
        drives.workingCopies[drive] = file
    }

    private val settings = SavedSettings(3, null, 1, "crt", 200, 40, 60, true)
    private val controls = SavedControls("p1", "TOUCHSCREEN", 0.8f)

    private fun stateWritten(id: String) = File(files.saveStatePathFor(id)).apply { writeText("state") }

    @Test
    fun aSaveRecordsTheDrivesSettingsAndGame() {
        inDrive(DiskSlotManager.DRIVE_1, tmp.newFile("Bandits.dsk"))
        inDrive(DiskSlotManager.DRIVE_HD, tmp.newFile("Nox.hdv"))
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
        inDrive(DiskSlotManager.DRIVE_1, tmp.newFile("Ultima V.dsk"))
        inDrive(DiskSlotManager.DRIVE_2, tmp.newFile("Ultima V Britannia.dsk"))
        drives.setWriteProtected(DiskSlotManager.DRIVE_2, true)
        stateWritten("w")
        val b = (capture.finish("w", null, null, settings, controls, hidden = false) as SaveStateCapture.Result.Saved).bookmark
        assertFalse(b.diskWriteProtected)
        assertTrue(b.disk2WriteProtected)
    }

    @Test
    fun aSaveWithTheKeyboardPulledDownRecordsWhereItGoesBack() {
        inDrive(DiskSlotManager.DRIVE_1, tmp.newFile("Ultima V.dsk"))
        stateWritten("u")
        val pulledDown = SavedControls("p1", "FULL_KEYBOARD", 0.8f, fullReturnMode = "TOUCHSCREEN")
        val r = capture.finish("u", null, null, settings, pulledDown, hidden = false, now = 7L)
        val b = (r as SaveStateCapture.Result.Saved).bookmark
        assertEquals("FULL_KEYBOARD", b.inputMode)
        assertEquals("TOUCHSCREEN", b.fullReturnMode)
        assertEquals("p1", b.profileId)
    }

    @Test
    fun aSaveRecordsWordsListsThatWereOn() {
        inDrive(DiskSlotManager.DRIVE_1, tmp.newFile("Zork I.dsk"))
        stateWritten("z")
        val words = SavedControls("p1", "WORDS", 1f, wordLists = "english,dos33")
        val b = (capture.finish("z", null, null, settings, words, hidden = false) as SaveStateCapture.Result.Saved).bookmark
        assertEquals("english,dos33", b.wordLists)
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
        assertFalse(File(files.saveStatePathFor("c")).exists())
        assertFalse(File(files.thumbnailPathFor("c")).exists())
    }

    @Test
    fun aDiskCopyThatFailsLeavesNoFilesAndPrunesCopies() {
        inDrive(DiskSlotManager.DRIVE_1, tmp.newFile("Karateka.dsk"))
        files.storeFails = true
        stateWritten("d")
        val r = capture.finish("d", null, null, settings, controls, hidden = false)
        assertEquals("Could not save the disk: no space", (r as SaveStateCapture.Result.Failed).message)
        assertFalse(File(files.saveStatePathFor("d")).exists())
        assertFalse(File(files.thumbnailPathFor("d")).exists())
        assertTrue(files.pruned)
    }
}
