package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.library.MediaFile

/**
 * A 1541 disk read track by track with nibtools' `nibread` (a `.nib`): the
 * protected originals' archive format. It starts with nibtools' header,
 * `MNIB-1541-RAW` (`read.c`); an Apple II `.nib` has no header at all.
 * VICE runs one from a G64 it converts it to (vice-libretro's `nib_convert`).
 */
object C64NibblerDump {
    const val EXTENSION = "nib"

    private val MAGIC = "MNIB-1541-RAW".toByteArray(Charsets.US_ASCII)

    /**
     * Why a dump's WRITE PROTECT stays ON: VICE runs it from a converted
     * copy, which our patch to VICE makes read-only (0009), so a game's
     * writes are refused rather than lost with the copy.
     */
    const val STAYS_PROTECTED =
        "This disk is a .nib dump. The C64 runs it from a converted copy, so changes can't be saved back to it " +
            "and write-protection stays ON.\nTo save games, use a .d64 or .g64 of the disk."

    /** True when [file] starts with nibtools' header. */
    fun isOne(file: MediaFile): Boolean = file.read(0, MAGIC.size)?.contentEquals(MAGIC) == true
}
