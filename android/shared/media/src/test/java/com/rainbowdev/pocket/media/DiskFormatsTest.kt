package com.rainbowdev.pocket.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The named sets every list of disk types is built from. */
class DiskFormatsTest {

    @Test
    fun theDisksAreEveryImageAndThePackedOnes() {
        assertEquals(setOf("dsk", "do", "po", "nib", "woz", "2mg", "2img", "hdv"), DiskFormats.IMAGES)
        assertEquals(DiskFormats.IMAGES + setOf("zip", "gz"), DiskFormats.DISKS)
    }

    /** The sets split the images: no type is in two of them. */
    @Test
    fun noTypeIsInTwoSets() {
        val parts = listOf(DiskFormats.SECTORS, DiskFormats.TWO_IMG, DiskFormats.NIBBLES, DiskFormats.HARD_DISKS, DiskFormats.PACKED)
        assertEquals(parts.sumOf { it.size }, parts.flatten().toSet().size)
    }

    /** The bug a hand-copied list had: .2img is a disk, as .2mg is. */
    @Test
    fun a2imgIsADisk() {
        assertTrue(DiskFormats.isDisk("Game.2IMG"))
        assertTrue(DiskFormats.isTwoImg("Game.2img"))
        assertFalse(DiskFormats.isDisk("Game.shk"))
        assertFalse(DiskFormats.isDisk("readme"))
    }
}
