package com.pocket6502.disk.library

import com.pocket6502.disk.library.LibraryStore.IigsCheck
import com.pocket6502.disk.library.LibraryStore.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which of a folder's disks are IIgs disks, as its snapshot remembers. */
class LibrarySnapshotIigsTest {

    private fun snapshot(sizes: Map<String, Long>, checks: Map<String, IigsCheck> = emptyMap()) = Snapshot(
        files = sizes.keys.map { it to "id-$it" }, folders = emptyList(), folderModified = 0, builtAt = 0,
        sizes = sizes.filterValues { it >= 0 }, iigsChecks = checks
    )

    @Test
    fun a35InchDiskCountsWithoutBeingRead() {
        val s = snapshot(mapOf("Arkanoid.po" to 819_200L, "Karateka.dsk" to 143_360L))
        assertEquals(setOf("arkanoid.po"), s.iigsDisks())
        assertFalse(s.needsIigsCheck("Arkanoid.po"))
        assertTrue(s.needsIigsCheck("Karateka.dsk"))
    }

    @Test
    fun aCheckedDiskCountsWhileItsSizeStaysTheSame() {
        val s = snapshot(
            mapOf("GS Disk.hdv" to 33_553_920L, "Total Replay.hdv" to 33_553_920L),
            mapOf("GS Disk.hdv" to IigsCheck(33_553_920L, iigs = true), "Total Replay.hdv" to IigsCheck(33_553_920L, iigs = false))
        )
        assertEquals(setOf("gs disk.hdv"), s.iigsDisks())
        assertFalse(s.needsIigsCheck("GS Disk.hdv"))
        assertFalse(s.needsIigsCheck("Total Replay.hdv"))
    }

    @Test
    fun aDiskWhoseSizeChangedIsCheckedAgain() {
        val s = snapshot(mapOf("GS Disk.hdv" to 40_000_000L), mapOf("GS Disk.hdv" to IigsCheck(33_553_920L, iigs = true)))
        assertEquals(emptySet<String>(), s.iigsDisks())
        assertTrue(s.needsIigsCheck("GS Disk.hdv"))
        assertEquals(emptyMap<String, IigsCheck>(), s.checksStillValid(mapOf("GS Disk.hdv" to 40_000_000L)))
        assertEquals(s.iigsChecks, s.checksStillValid(mapOf("GS Disk.hdv" to 33_553_920L)))
    }

    /** A disk added by a download has no size until the next UPDATE: checked, never counted by size. */
    @Test
    fun aDiskWithoutASizeIsChecked() {
        val s = snapshot(mapOf("Downloaded.po" to -1L))
        assertEquals(emptySet<String>(), s.iigsDisks())
        assertTrue(s.needsIigsCheck("Downloaded.po"))
        val checked = s.copy(iigsChecks = mapOf("Downloaded.po" to IigsCheck(-1L, iigs = true)))
        assertEquals(setOf("downloaded.po"), checked.iigsDisks())
    }
}
