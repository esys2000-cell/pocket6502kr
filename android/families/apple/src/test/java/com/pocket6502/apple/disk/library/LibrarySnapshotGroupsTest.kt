package com.pocket6502.apple.disk.library

import com.pocket6502.apple.core.AppleLibrary
import com.pocket6502.apple.core.AppleModel.Companion.IIGS_GROUP
import com.rainbowdev.pocket.library.LibraryStore.GroupCheck
import com.rainbowdev.pocket.library.LibraryStore.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which machine a folder's disks are for (Apple's rules: the IIgs), as its snapshot remembers. */
class LibrarySnapshotGroupsTest {
    private val rules = AppleLibrary.rules

    private fun snapshot(sizes: Map<String, Long>, checks: Map<String, GroupCheck> = emptyMap()) = Snapshot(
        files = sizes.keys.map { it to "id-$it" }, folders = emptyList(), folderModified = 0, builtAt = 0,
        sizes = sizes.filterValues { it >= 0 }, groupChecks = checks
    )

    private fun Snapshot.iigsDisks() = diskGroups(rules).filterValues { it == IIGS_GROUP }.keys
    private fun Snapshot.needsCheck(name: String) = needsGroupCheck(name, rules)
    private fun iigs(size: Long) = GroupCheck(size, IIGS_GROUP.id)
    private fun none(size: Long) = GroupCheck(size, null)

    @Test
    fun a35InchDiskCountsWithoutBeingRead() {
        val s = snapshot(mapOf("Arkanoid.po" to 819_200L, "Karateka.dsk" to 143_360L))
        assertEquals(setOf("arkanoid.po"), s.iigsDisks())
        assertFalse(s.needsCheck("Arkanoid.po"))
        assertTrue(s.needsCheck("Karateka.dsk"))
    }

    @Test
    fun aCheckedDiskCountsWhileItsSizeStaysTheSame() {
        val s = snapshot(
            mapOf("GS Disk.hdv" to 33_553_920L, "Total Replay.hdv" to 33_553_920L),
            mapOf("GS Disk.hdv" to iigs(33_553_920L), "Total Replay.hdv" to none(33_553_920L))
        )
        assertEquals(setOf("gs disk.hdv"), s.iigsDisks())
        assertFalse(s.needsCheck("GS Disk.hdv"))
        assertFalse(s.needsCheck("Total Replay.hdv"))
    }

    @Test
    fun aDiskWhoseSizeChangedIsCheckedAgain() {
        val s = snapshot(mapOf("GS Disk.hdv" to 40_000_000L), mapOf("GS Disk.hdv" to iigs(33_553_920L)))
        assertEquals(emptySet<String>(), s.iigsDisks())
        assertTrue(s.needsCheck("GS Disk.hdv"))
        assertEquals(emptyMap<String, GroupCheck>(), s.checksStillValid(mapOf("GS Disk.hdv" to 40_000_000L)))
        assertEquals(s.groupChecks, s.checksStillValid(mapOf("GS Disk.hdv" to 33_553_920L)))
    }

    /** A disk added by a download has no size until the next UPDATE: checked, never counted by size. */
    @Test
    fun aDiskWithoutASizeIsChecked() {
        val s = snapshot(mapOf("Downloaded.po" to -1L))
        assertEquals(emptySet<String>(), s.iigsDisks())
        assertTrue(s.needsCheck("Downloaded.po"))
        val checked = s.copy(groupChecks = mapOf("Downloaded.po" to iigs(-1L)))
        assertEquals(setOf("downloaded.po"), checked.iigsDisks())
    }

    /**
     * A folder built before sizes were kept (the bug of 2026-11-05: its IIgs
     * disks had no badge, and BOOT put them in the IIe): one listing gives
     * them, and its 3.5" disks are IIgs disks from then on.
     */
    @Test
    fun anOlderFolderGetsItsSizesFromAListing() {
        val old = snapshot(mapOf("1942.2mg" to -1L, "Arkanoid.po" to -1L, "Karateka.dsk" to 143_360L))
        assertTrue(old.missesSizes)
        assertEquals(emptySet<String>(), old.iigsDisks())

        val listed = mapOf("1942.2mg" to 819_264L, "Arkanoid.po" to 819_200L, "Karateka.dsk" to 999L, "New.dsk" to 143_360L)
        val filled = old.withListedSizes(listed)!!
        assertFalse(filled.missesSizes)
        assertEquals(setOf("1942.2mg", "arkanoid.po"), filled.iigsDisks())
        // A size it had stays; a file it didn't list isn't added (that's UPDATE's).
        assertEquals(143_360L, filled.sizeOf("Karateka.dsk"))
        assertEquals(old.files, filled.files)
    }

    /** A check naming a group this version doesn't know counts as none, and isn't made again at that size. */
    @Test
    fun aCheckOfAnUnknownGroupIsNone() {
        val s = snapshot(mapOf("Future.hdv" to 1_000L), mapOf("Future.hdv" to GroupCheck(1_000L, "amiga")))
        assertEquals(emptySet<String>(), s.iigsDisks())
        assertFalse(s.needsCheck("Future.hdv"))
    }

    @Test
    fun aListingWithNothingNewChangesNothing() {
        val s = snapshot(mapOf("A.po" to -1L))
        assertEquals(null, s.withListedSizes(emptyMap()))
        // The storage gave no size (0): still unknown.
        assertEquals(null, s.withListedSizes(mapOf("A.po" to 0L)))
        assertEquals(null, snapshot(mapOf("A.po" to 819_200L)).withListedSizes(mapOf("A.po" to 1L)))
    }
}
