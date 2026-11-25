package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId

/**
 * The Amiga's floppy drives (SHARED_MODULES_DESIGN.md 17.2): DF0, the
 * internal one, where the core swaps disks during play, and DF1, the
 * external drive most owners had, which PUAE fills only at a start (its
 * multidrive list). DF2 and DF3 aren't offered: few games used them. Hard
 * drives and WHDLoad come in stage 2; `.ipf` needs CAPSImage, whose
 * licence is non-commercial, so it isn't taken.
 */
object AmigaSlots {
    /** Floppy images: plain, gzipped and DiskMasher-packed. */
    val DISKS = setOf("adf", "adz", "dms")

    /** Every file the Amiga takes. */
    val FORMATS = DISKS

    /** A double-density floppy is 880 KB; an `.adz` or `.dms` is smaller, a long-track `.adf` a little bigger. */
    const val LARGEST_BYTES = 2L * 1024 * 1024

    /** The internal drive, the one the Amiga starts from. WRITE PROTECT: a read-only disk, the Amiga's writes refused; a packed one always ([AmigaPackedDisks]). */
    val DF0 = MediaSlot(
        SlotId(30), MediaKind.FLOPPY, "DF0", DISKS, boots = true,
        hasLight = true, takesWriteProtect = true, maxBytes = LARGEST_BYTES, filePrefix = "_amiga_df0", unnamedFile = "disk.adf"
    )

    /** The external drive: its disk goes in at the next start. */
    val DF1 = MediaSlot(
        SlotId(31), MediaKind.FLOPPY, "DF1", DISKS, boots = false, onlyAtStart = true,
        hasLight = true, takesWriteProtect = true, maxBytes = LARGEST_BYTES, filePrefix = "_amiga_df1", unnamedFile = "disk.adf"
    )

    val ALL = listOf(DF0, DF1)
}
