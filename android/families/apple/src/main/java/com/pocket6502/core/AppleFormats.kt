package com.pocket6502.core

import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.media.DiskUnpack

/**
 * The Apple's disk files, by extension (lowercase, no dot). The one place
 * they're listed: its drives, readers and catalogs take their lists from
 * here, so they agree on what's a disk (a `.2img` once went missing from
 * one hand-copied list).
 */
object AppleFormats {
    /** Sector images: 5.25" (DOS or ProDOS order), 3.5", or a hard disk as a big `po`. */
    val SECTORS = setOf("dsk", "do", "po")

    /** Disk images with a 2IMG header (`TwoImgHeader`): 3.5" or a hard disk, sometimes 5.25". */
    val TWO_IMG = setOf("2mg", "2img")

    /** Track-level images: `nib` is 5.25" only, `woz` 5.25" or 3.5". */
    val NIBBLES = setOf("nib", "woz")

    /** Hard disk images at any size. */
    val HARD_DISKS = setOf("hdv")

    /** Disk images an emulator opens as they are. */
    val IMAGES = SECTORS + TWO_IMG + NIBBLES + HARD_DISKS

    /** What its drives take: an image, or a zip of one (a `.gz` of one they take as its image). */
    val DISKS = IMAGES + Packing.ZIP

    /** Its packed disks, unpacked: the disk inside is one of its [IMAGES]. */
    val UNPACK = DiskUnpack(IMAGES)

    /**
     * ShrinkIt archives (`shk`, `sdk`, and `bxy` wrapped in Binary II): they
     * hold disks or files, but neither emulator opens them and the app
     * doesn't unpack them.
     */
    val SHRINKIT = setOf("shk", "sdk", "bxy")

    fun isImage(fileName: String): Boolean = fileExtension(fileName) in IMAGES

    fun isTwoImg(fileName: String): Boolean = fileExtension(fileName) in TWO_IMG

    fun isShrinkIt(fileName: String): Boolean = fileExtension(fileName) in SHRINKIT
}
