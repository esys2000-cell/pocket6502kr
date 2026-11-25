package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.library.LibraryStore.KeptClaim
import com.rainbowdev.pocket.library.LibraryStore.Recognized
import com.rainbowdev.pocket.library.LibraryStore.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which machine a folder's files are for, as its snapshot keeps their
 * recognitions ([Snapshot.folderFiles], [Snapshot.needsLook]): with the Orb,
 * whose Mark and Grand take the same disks, and the Kit.
 */
class SnapshotRecognitionsTest {
    /** The Orb reads its disks to tell the Mark's from the Grand's, but for a `.nib`, which its size settles. */
    private val orb = object : GameRules by ORB_GAMES {
        override fun recognize(file: MediaFile): List<Claim> =
            if (file.disk.endsWith(".nib") && file.size == NIB) listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SHAPE))
            else listOfNotNull(file.read(0, 1)?.let { Claim(OrbModel.GRAND_GROUP, Certainty.BY_SIGNATURE) })
    }
    private val machines = FileMachines(listOf(FileMachines.Family(orb, OrbModel.CATALOG), FileMachines.Family(KIT_GAMES, KitModel.CATALOG)))
    private val rules = CombinedGameRules(machines)
    private val orbs = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP)

    private fun snapshot(sizes: Map<String, Long>, recognitions: Map<String, Recognized> = emptyMap()) = Snapshot(
        files = sizes.keys.map { it to "id-$it" }, folders = emptyList(), folderModified = 0, builtAt = 0,
        sizes = sizes.filterValues { it >= 0 }, recognitions = recognitions
    )

    private fun grand(size: Long) = Recognized(size, listOf(KeptClaim(OrbModel.GRAND_GROUP.id, Certainty.BY_SIGNATURE)))

    private fun Snapshot.machineOf(name: String) = folderFiles(machines, rules).machines.getValue(name)

    @Test
    fun aFileOneMachineTakesIsNeverLookedAt() {
        val s = snapshot(mapOf("Blocks.kit" to 100L, "Lode.dsk" to 143_360L))
        assertFalse("the Kit's alone", s.needsLook("Blocks.kit", machines, rules))
        assertTrue("the Mark's or the Grand's", s.needsLook("Lode.dsk", machines, rules))
        assertEquals(FileMachine.Known(KitModel.GROUP, Certainty.BY_EXTENSION, listOf(KitModel.GROUP)), s.machineOf("Blocks.kit"))
    }

    /** Its name and size settle it: worked out each time, never opened, nothing kept for it. */
    @Test
    fun aFileItsSizeSettlesIsNeverOpenedNorKept() {
        val s = snapshot(mapOf("Karateka.nib" to NIB))
        assertFalse(s.needsLook("Karateka.nib", machines, rules))
        assertEquals(FileMachine.Known(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, orbs), s.machineOf("Karateka.nib"))
    }

    @Test
    fun aRecognitionHoldsWhileItsSizeStaysTheSame() {
        val s = snapshot(mapOf("GS Disk.hdv" to 33_553_920L), mapOf("GS Disk.hdv" to grand(33_553_920L)))
        assertFalse(s.needsLook("GS Disk.hdv", machines, rules))
        assertEquals(FileMachine.Known(OrbModel.GRAND_GROUP, Certainty.BY_SIGNATURE, orbs), s.machineOf("GS Disk.hdv"))
    }

    @Test
    fun aFileWhoseSizeChangedIsLookedAtAgain() {
        val s = snapshot(mapOf("GS Disk.hdv" to 40_000_000L), mapOf("GS Disk.hdv" to grand(33_553_920L)))
        assertTrue(s.needsLook("GS Disk.hdv", machines, rules))
        assertEquals("not looked at, at this size", FileMachine.NotLooked(OrbModel.MARK_GROUP, orbs), s.machineOf("GS Disk.hdv"))
        assertEquals(emptyMap<String, Recognized>(), s.recognitionsStillValid(mapOf("GS Disk.hdv" to 40_000_000L)))
        assertEquals(s.recognitions, s.recognitionsStillValid(mapOf("GS Disk.hdv" to 33_553_920L)))
    }

    /** A file a download added has no size until a listing gives one: recognised at none, then again at its size. */
    @Test
    fun aFileWithoutASizeIsRecognisedAgainOnceItHasOne() {
        val s = snapshot(mapOf("Downloaded.po" to -1L), mapOf("Downloaded.po" to grand(-1L)))
        assertFalse(s.needsLook("Downloaded.po", machines, rules))
        val listed = s.withListedSizes(mapOf("Downloaded.po" to 819_200L))!!
        assertTrue(listed.needsLook("Downloaded.po", machines, rules))
    }

    /** A recognition naming a machine this version doesn't know (a newer one's) is made again, not read as unknown. */
    @Test
    fun aRecognitionOfAMachineThisVersionDoesntKnowIsMadeAgain() {
        val later = Recognized(1_000L, listOf(KeptClaim("a_later_machine", Certainty.BY_SIGNATURE)))
        val s = snapshot(mapOf("Future.hdv" to 1_000L), mapOf("Future.hdv" to later))
        assertTrue(s.needsLook("Future.hdv", machines, rules))
        assertEquals(FileMachine.NotLooked(OrbModel.MARK_GROUP, orbs), s.machineOf("Future.hdv"))
    }

    /** No family claimed it: unknown, kept so it isn't read again; BOOT asks. */
    @Test
    fun aFileNobodyClaimedStaysUnknownAndIsntReadAgain() {
        val s = snapshot(mapOf("Odd.crt" to 10L), mapOf("Odd.crt" to Recognized(10L, emptyList())))
        assertFalse(s.needsLook("Odd.crt", machines, rules))
        val crt = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP, KitModel.GROUP)
        assertEquals(FileMachine.Unknown(crt, tied = crt, likely = null), s.machineOf("Odd.crt"))
    }

    @Test
    fun aListingWithNothingNewChangesNothing() {
        val s = snapshot(mapOf("A.po" to -1L))
        assertEquals(null, s.withListedSizes(emptyMap()))
        // The storage gave no size (0): still unknown.
        assertEquals(null, s.withListedSizes(mapOf("A.po" to 0L)))
        assertEquals(null, snapshot(mapOf("A.po" to 819_200L)).withListedSizes(mapOf("A.po" to 1L)))
    }

    private companion object {
        const val NIB = 232_960L
    }
}
