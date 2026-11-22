package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.D2
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.media.FakeDrives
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
    /** The machine's drives: the Orb's. */
    private val orb = OrbSlots.ALL

    /** User files by URI and their content hash (absent = gone). */
    private val userFiles get() = drives.userHashes
    /** The save's disk copies, by hash. */
    private val snapshots get() = files.copies

    private fun karateka(hash: String? = "h1", uri: String = "content://games/Karateka.dsk") =
        SavedMedium("Karateka.dsk", uri, hash, path = null)

    private fun save(d1Hash: String? = "h1", d1Uri: String = "content://games/Karateka.dsk") =
        GameBookmark(media = mapOf(D1 to karateka(d1Hash, d1Uri)))

    @Test
    fun unchangedFilesNeedNoQuestion() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        snapshots += "h1"
        assertEquals(SaveStateDisks.Check.Ready, disks.check(save(), orb))
    }

    @Test
    fun aFileChangedSinceTheSaveAsksBeforeRollingBack() {
        userFiles["content://games/Karateka.dsk"] = "newer"
        snapshots += "h1"
        assertEquals(SaveStateDisks.Check.NeedsConfirmation(listOf("Karateka.dsk"), emptyList()), disks.check(save(), orb))
    }

    @Test
    fun aFileGoneFromTheFolderIsListedAsMissing() {
        snapshots += "h1"
        assertEquals(SaveStateDisks.Check.NeedsConfirmation(emptyList(), listOf("Karateka.dsk")), disks.check(save(), orb))
    }

    @Test
    fun anOldSaveWithoutACopyNeedsTheUsersFile() {
        val check = disks.check(save(d1Hash = null), orb)
        assertEquals(SaveStateDisks.Check.Error("Disk file not found: Karateka.dsk"), check)
    }

    @Test
    fun mountingPutsExactlyTheSavesDisksInAndEmptiesTheRest() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        snapshots += "h1"
        val warnings = mutableListOf<String>()
        assertNull(disks.mount(save(), orb, allowRollback = false, confirmedMissing = emptyList(), warnings = warnings))
        assertEquals(
            listOf("copy 1 Karateka.dsk reach=content://games/Karateka.dsk", "eject 2", "eject ${HD.number}") +
                listOf(OrbSlots.TAPE, OrbSlots.CARTRIDGE).map { "eject ${it.id.number}" },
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
            "Karateka.dsk has changed since it was checked. Load the save state again.",
            disks.mount(save(), orb, allowRollback = false, confirmedMissing = emptyList(), warnings = warnings)
        )
        drives.log.clear()
        assertNull(disks.mount(save(), orb, allowRollback = true, confirmedMissing = emptyList(), warnings = warnings))
        assertTrue("rolled back at once", "writeBack 1" in drives.log)
    }

    @Test
    fun aMissingFileWarnsOnlyIfTheUserWasNotAlreadyTold() {
        snapshots += "h1"
        val told = mutableListOf<String>()
        disks.mount(save(), orb, allowRollback = false, confirmedMissing = listOf("Karateka.dsk"), warnings = told)
        assertTrue(told.isEmpty())
        val notTold = mutableListOf<String>()
        disks.mount(save(), orb, allowRollback = false, confirmedMissing = emptyList(), warnings = notTold)
        assertTrue(notTold.single().startsWith("\"Karateka.dsk\" is no longer in your library folder."))
        assertTrue("the private copy isn't tied to a file", "copy 1 Karateka.dsk reach=null" in drives.log)
    }

    @Test
    fun unsupportedAndFailedMountsAreReported() {
        val txt = GameBookmark(media = mapOf(D1 to SavedMedium("readme.txt", "content://x/readme.txt", hash = null, path = null)))
        assertEquals("This drive can't use readme.txt.", disks.mount(txt, orb, false, emptyList(), mutableListOf()))
        snapshots += "h1"
        drives.failMount = true
        assertEquals("Could not load the saved disk Karateka.dsk: disk full", disks.mount(save(), orb, false, emptyList(), mutableListOf()))
    }

    @Test
    fun olderSavesWithoutAStoredNameTakeItFromTheUri() {
        val b = GameBookmark(media = mapOf(
            D2 to SavedMedium(name = null, uri = "content://games/Side%20B/disk2.dsk", hash = null, path = null),
            HD to SavedMedium(name = null, uri = null, hash = "hd", path = null)
        ))
        val found = disks.disks(b, orb)
        assertEquals(listOf(D2 to "disk2.dsk", HD to "disk.hdv"), found.map { it.slot to it.fileName })
    }

    @Test
    fun writeProtectComesBackWithTheDisksItWasSavedWith() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        userFiles["content://games/Side B.dsk"] = "h2"
        snapshots += "h1"
        val b = GameBookmark(media = mapOf(
            D1 to karateka().copy(writeProtected = true),
            D2 to SavedMedium("Side B.dsk", "content://games/Side B.dsk", hash = null, path = null, writeProtected = false)
        ))
        assertNull(disks.mount(b, orb, allowRollback = false, confirmedMissing = emptyList(), warnings = mutableListOf()))
        val mounted = drives.log.indexOf("copy 1 Karateka.dsk reach=content://games/Karateka.dsk")
        assertTrue("protected after it's in the drive", mounted >= 0 && mounted < drives.log.indexOf("protect 1 true"))
        assertTrue("D2 wasn't protected", drives.log.none { it.startsWith("protect 2") })
    }

    @Test
    fun anOlderSaveLoadsWithoutWriteProtect() {
        userFiles["content://games/Karateka.dsk"] = "h1"
        snapshots += "h1"
        assertNull(disks.mount(save(), orb, allowRollback = false, confirmedMissing = emptyList(), warnings = mutableListOf()))
        assertTrue(drives.log.none { it.startsWith("protect") })
    }

    @Test
    fun aSaveLoadsIntoItsMachinesDrivesAndLeavesAnotherFamilysAlone() {
        val both = FakeDrives(OrbSlots.ALL + KitSlots.ALL)
        both.userHashes["content://games/Karateka.dsk"] = "h1"
        both.insert(D2, "Side B.dsk")
        both.insert(KitSlots.CARTRIDGE.id, "Blocks.kit")
        assertNull(SaveStateDisks(both, files).mount(save(d1Hash = null), orb, false, emptyList(), mutableListOf()))
        assertEquals("Karateka.dsk", both.fileName(D1))
        assertNull(both.fileName(D2))
        assertEquals("Blocks.kit", both.fileName(KitSlots.CARTRIDGE.id))
    }
}
