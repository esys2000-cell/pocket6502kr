package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SaveStateDisksTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val drives = FakeDrives()
    private val files by lazy { FakeSaveFiles(tmp.root) }
    private val disks by lazy { SaveStateDisks(drives, files) }

    /** User files by URI and their content hash (absent = gone). */
    private val userFiles get() = drives.userHashes
    /** The save's disk copies, by hash. */
    private val snapshots get() = files.copies

    private fun save(d1Hash: String? = "h1", d1Uri: String = "content://games/Karateka.dsk") = GameBookmark(
        diskUri = d1Uri, diskName = "Karateka.dsk", diskHash = d1Hash
    )

    @Test
    fun unchangedFilesNeedNoQuestion() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        snapshots += "h1"
        assertEquals(SaveStateDisks.Check.Ready, disks.check(save()))
    }

    @Test
    fun aFileChangedSinceTheSaveAsksBeforeRollingBack() {
        userFiles["content://games/Karateka.dsk"] = "newer"
        snapshots += "h1"
        assertEquals(SaveStateDisks.Check.NeedsConfirmation(listOf("Karateka.dsk"), emptyList()), disks.check(save()))
    }

    @Test
    fun aFileGoneFromTheFolderIsListedAsMissing() {
        snapshots += "h1"
        assertEquals(SaveStateDisks.Check.NeedsConfirmation(emptyList(), listOf("Karateka.dsk")), disks.check(save()))
    }

    @Test
    fun anOldSaveWithoutACopyNeedsTheUsersFile() {
        val check = disks.check(save(d1Hash = null))
        assertEquals(SaveStateDisks.Check.Error("Disk file not found: Karateka.dsk"), check)
    }

    @Test
    fun mountingPutsExactlyTheSavesDisksInAndEmptiesTheRest() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        snapshots += "h1"
        val warnings = mutableListOf<String>()
        assertNull(disks.mount(save(), allowRollback = false, confirmedMissing = emptyList(), warnings = warnings))
        assertEquals(
            listOf("copy 1 Karateka.dsk reach=content://games/Karateka.dsk", "eject 2", "eject ${DiskSlotManager.DRIVE_HD}"),
            drives.log
        )
        assertTrue(warnings.isEmpty())
    }

    @Test
    fun aFileChangedAfterTheCheckStopsTheLoadUnlessRollbackWasAgreed() {
        userFiles["content://games/Karateka.dsk"] = "newer"
        snapshots += "h1"
        val warnings = mutableListOf<String>()
        assertEquals(
            "Karateka.dsk changed since the check. Load the save state again.",
            disks.mount(save(), allowRollback = false, confirmedMissing = emptyList(), warnings = warnings)
        )
        drives.log.clear()
        assertNull(disks.mount(save(), allowRollback = true, confirmedMissing = emptyList(), warnings = warnings))
        assertTrue("rolled back at once", "writeBack 1" in drives.log)
    }

    @Test
    fun aMissingFileWarnsOnlyIfTheUserWasNotAlreadyTold() {
        snapshots += "h1"
        val told = mutableListOf<String>()
        disks.mount(save(), allowRollback = false, confirmedMissing = listOf("Karateka.dsk"), warnings = told)
        assertTrue(told.isEmpty())
        val notTold = mutableListOf<String>()
        disks.mount(save(), allowRollback = false, confirmedMissing = emptyList(), warnings = notTold)
        assertTrue(notTold.single().startsWith("\"Karateka.dsk\" is no longer in your disk folder."))
        assertTrue("the private copy isn't tied to a file", "copy 1 Karateka.dsk reach=null" in drives.log)
    }

    @Test
    fun unsupportedAndFailedMountsAreReported() {
        val txt = GameBookmark(diskUri = "content://x/readme.txt", diskName = "readme.txt")
        assertEquals("Unsupported: readme.txt", disks.mount(txt, false, emptyList(), mutableListOf()))
        snapshots += "h1"
        drives.failMount = true
        assertEquals("Could not load the saved disk Karateka.dsk: disk full", disks.mount(save(), false, emptyList(), mutableListOf()))
    }

    @Test
    fun olderSavesWithoutAStoredNameTakeItFromTheUri() {
        val b = GameBookmark(diskUri = "", diskName = "", disk2Uri = "content://games/Side%20B/disk2.dsk", hdHash = "hd")
        val found = disks.disks(b)
        assertEquals(listOf(2 to "disk2.dsk", DiskSlotManager.DRIVE_HD to "disk.hdv"), found.map { it.drive to it.fileName })
    }

    @Test
    fun writeProtectComesBackWithTheDisksItWasSavedWith() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        userFiles["content://games/Side B.dsk"] = "h2"
        snapshots += "h1"
        val b = save().copy(
            diskWriteProtected = true,
            disk2Uri = "content://games/Side B.dsk", disk2Name = "Side B.dsk", disk2WriteProtected = false
        )
        assertNull(disks.mount(b, allowRollback = false, confirmedMissing = emptyList(), warnings = mutableListOf()))
        val mounted = drives.log.indexOf("copy 1 Karateka.dsk reach=content://games/Karateka.dsk")
        assertTrue("protected after it's in the drive", mounted >= 0 && mounted < drives.log.indexOf("protect 1 true"))
        assertTrue("D2 wasn't protected", drives.log.none { it.startsWith("protect 2") })
    }

    @Test
    fun anOlderSaveLoadsWithoutWriteProtect() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        snapshots += "h1"
        assertNull(disks.mount(save(), allowRollback = false, confirmedMissing = emptyList(), warnings = mutableListOf()))
        assertTrue(drives.log.none { it.startsWith("protect") })
    }
}
