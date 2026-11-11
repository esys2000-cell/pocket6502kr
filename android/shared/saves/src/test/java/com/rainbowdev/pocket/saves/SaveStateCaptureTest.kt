package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.D2
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.FakeDrives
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
    private fun inDrive(drive: SlotId, file: File) {
        drives.insert(drive, file.name, "Games/${file.name}")
        drives.workingCopies[drive] = file
    }

    private val settings = SavedSettings(3, null, 1, "crt", 200, 40, 60, true, controlPorts = listOf("1351", "joystick-1"))
    private val controls = SavedControls("p1", "TOUCHSCREEN", 0.8f)

    private fun stateWritten(id: String) = File(files.saveStatePathFor(id)).apply { writeText("state") }

    @Test
    fun aSaveRecordsTheDrivesSettingsAndGame() {
        inDrive(D1, tmp.newFile("Bandits.dsk"))
        inDrive(HD, tmp.newFile("Nox.hdv"))
        stateWritten("a")
        val game = RunningGame("Nox Archaist", "Nox.hdv", "Games/Nox.hdv", setOf("Nox.hdv"))
        val r = capture.finish("a", null, game, OrbSlots.ALL, settings, controls, hidden = false, now = 42L)
        val b = (r as SaveStateCapture.Result.Saved).bookmark
        assertEquals(listOf(D1, HD), b.media.keys.toList())
        assertEquals("Bandits.dsk", b.media[D1]?.name)
        assertEquals("hash-Bandits.dsk", b.media[D1]?.hash)
        assertEquals("Nox.hdv", b.media[HD]?.name)
        assertEquals("Games/Nox.hdv", b.media[HD]?.path)
        assertEquals(null, b.media[D2])
        assertEquals("Nox Archaist", b.gameTitle)
        assertEquals(200, b.speedPercent)
        assertEquals("crt", b.videoShaderId)
        assertEquals(listOf("1351", "joystick-1"), b.controlPorts)
        assertEquals("TOUCHSCREEN", b.inputMode)
        assertEquals(null, b.fullReturnMode)
        assertEquals(42L, b.createdAt)
        assertFalse(b.hidden)
        assertFalse(b.media.values.any { it.writeProtected })
    }

    @Test
    fun aSaveRecordsWriteProtectPerDrive() {
        inDrive(D1, tmp.newFile("Ultima V.dsk"))
        inDrive(D2, tmp.newFile("Ultima V Britannia.dsk"))
        drives.setWriteProtected(D2, true)
        stateWritten("w")
        val b = (capture.finish("w", null, null, OrbSlots.ALL, settings, controls, hidden = false) as SaveStateCapture.Result.Saved).bookmark
        assertFalse(b.media[D1]!!.writeProtected)
        assertTrue(b.media[D2]!!.writeProtected)
    }

    @Test
    fun aSaveWithTheKeyboardPulledDownRecordsWhereItGoesBack() {
        inDrive(D1, tmp.newFile("Ultima V.dsk"))
        stateWritten("u")
        val pulledDown = SavedControls("p1", "FULL_KEYBOARD", 0.8f, fullReturnMode = "TOUCHSCREEN")
        val r = capture.finish("u", null, null, OrbSlots.ALL, settings, pulledDown, hidden = false, now = 7L)
        val b = (r as SaveStateCapture.Result.Saved).bookmark
        assertEquals("FULL_KEYBOARD", b.inputMode)
        assertEquals("TOUCHSCREEN", b.fullReturnMode)
        assertEquals("p1", b.profileId)
    }

    @Test
    fun aSaveRecordsWordsListsThatWereOn() {
        inDrive(D1, tmp.newFile("Zork I.dsk"))
        stateWritten("z")
        val words = SavedControls("p1", "WORDS", 1f, wordLists = "english,dos33")
        val b = (capture.finish("z", null, null, OrbSlots.ALL, settings, words, hidden = false) as SaveStateCapture.Result.Saved).bookmark
        assertEquals("english,dos33", b.wordLists)
    }

    @Test
    fun aGameRunningFromMemoryWithNoDiskCanStillBeSaved() {
        // Start Bandits, eject the disk, then save (what RESUME? showed).
        stateWritten("b")
        val game = RunningGame("Bandits", "Bandits.dsk", null, setOf("Bandits.dsk"))
        val b = (capture.finish("b", null, game, OrbSlots.ALL, settings, controls, hidden = true) as SaveStateCapture.Result.Saved).bookmark
        assertEquals(emptyMap<SlotId, SavedMedium>(), b.media)
        assertTrue(b.noDisksInDrives)
        assertTrue(b.hidden)
    }

    @Test
    fun noDiskAndNoGameIsNothingToSaveAndLeavesNoFiles() {
        stateWritten("c")
        val r = capture.finish("c", null, null, OrbSlots.ALL, settings, controls, hidden = false)
        assertEquals("No disk loaded", (r as SaveStateCapture.Result.Failed).message)
        assertFalse(File(files.saveStatePathFor("c")).exists())
        assertFalse(File(files.thumbnailPathFor("c")).exists())
    }

    @Test
    fun aDiskCopyThatFailsLeavesNoFilesAndPrunesCopies() {
        inDrive(D1, tmp.newFile("Karateka.dsk"))
        files.storeFails = true
        stateWritten("d")
        val r = capture.finish("d", null, null, OrbSlots.ALL, settings, controls, hidden = false)
        assertEquals("Could not save the disk: no space", (r as SaveStateCapture.Result.Failed).message)
        assertFalse(File(files.saveStatePathFor("d")).exists())
        assertFalse(File(files.thumbnailPathFor("d")).exists())
        assertTrue(files.pruned)
    }

    @Test
    fun aSaveHoldsTheRunningMachinesDrivesOnly() {
        val both = FakeDrives(OrbSlots.ALL + KitSlots.ALL)
        both.insert(D1, "Karateka.dsk")
        both.workingCopies[D1] = tmp.newFile("Karateka.dsk")
        both.insert(KitSlots.CARTRIDGE.id, "Blocks.kit")
        both.workingCopies[KitSlots.CARTRIDGE.id] = tmp.newFile("Blocks.kit")
        stateWritten("k")
        val r = SaveStateCapture(both, files).finish("k", null, null, KitSlots.ALL, settings, controls, hidden = false)
        assertEquals(listOf(KitSlots.CARTRIDGE.id), (r as SaveStateCapture.Result.Saved).bookmark.media.keys.toList())
    }
}
