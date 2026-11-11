package com.pocket6502.core

import com.rainbowdev.pocket.media.DiskUnpack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The named sets every list of the Apple's disk types is built from. */
class AppleFormatsTest {

    @Test
    fun theDisksAreEveryImageAndThePackedOnes() {
        assertEquals(setOf("dsk", "do", "po", "nib", "woz", "2mg", "2img", "hdv"), AppleFormats.IMAGES)
        assertEquals(AppleFormats.IMAGES + setOf("zip", "gz"), AppleFormats.DISKS)
    }

    /** What the Apple's drives take, together, is its disks: no more. */
    @Test
    fun itsDrivesTakeItsDisks() {
        assertEquals(AppleFormats.DISKS, AppleSlots.ALL.flatMap { it.formats }.toSet())
    }

    /** The sets split the images: no type is in two of them. */
    @Test
    fun noTypeIsInTwoSets() {
        val parts = listOf(AppleFormats.SECTORS, AppleFormats.TWO_IMG, AppleFormats.NIBBLES, AppleFormats.HARD_DISKS, DiskUnpack.PACKED)
        assertEquals(parts.sumOf { it.size }, parts.flatten().toSet().size)
    }

    /** The bug a hand-copied list had: .2img is a disk, as .2mg is. */
    @Test
    fun a2imgIsADisk() {
        assertTrue(AppleFormats.isImage("Game.2IMG"))
        assertTrue(AppleFormats.isTwoImg("Game.2img"))
        assertFalse(AppleFormats.isImage("Game.shk"))
        assertFalse(AppleFormats.isImage("readme"))
    }
}
