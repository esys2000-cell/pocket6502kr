package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId

/**
 * The Amiga's internal floppy drive, DF0 (SHARED_MODULES_DESIGN.md 17.2),
 * where the core swaps its disks. PUAE has DF1 to DF3 too, the external
 * drives: not offered yet. Hard drives and WHDLoad come in stage 2; `.ipf` needs CAPSImage, whose licence is non-commercial,
 * so it isn't taken.
 */
object AmigaSlots {
    /** Floppy images: plain, gzipped and DiskMasher-packed. */
    val DISKS = setOf("adf", "adz", "dms")

    /** Every file the Amiga takes. */
    val FORMATS = DISKS

    /** A double-density floppy is 880 KB; an `.adz` or `.dms` is smaller, a long-track `.adf` a little bigger. */
    const val LARGEST_BYTES = 2L * 1024 * 1024

    /** WRITE PROTECT: a read-only disk, the Amiga's writes refused; a packed one always ([AmigaPackedDisks]). */
    val DF0 = MediaSlot(
        SlotId(30), MediaKind.FLOPPY, "DF0", DISKS, boots = true,
        hasLight = true, takesWriteProtect = true, maxBytes = LARGEST_BYTES, filePrefix = "_amiga_df0", unnamedFile = "disk.adf"
    )

    val ALL = listOf(DF0)
}
