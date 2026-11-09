package com.pocket6502.core

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.DiskFormats

/** The Apple II's drives: D1 and D2 (the floppies in slot 6) and the hard disk in slot 7. */
object AppleSlots {
    private val FLOPPIES = DiskFormats.DISKS - DiskFormats.HARD_DISKS

    /**
     * A 32 MB hard disk plus headers. The floppies aren't held tighter: a
     * WOZ flux image runs to several MB, and a .2mg holds any size.
     */
    private const val MAX_BYTES = 40L * 1024 * 1024

    val D1 = MediaSlot(
        SlotId(1), MediaKind.FLOPPY, "D1", FLOPPIES, boots = true,
        hasLight = true, takesWriteProtect = true, maxBytes = MAX_BYTES, filePrefix = "_d1", unnamedFile = "disk1.dsk"
    )
    val D2 = MediaSlot(
        SlotId(2), MediaKind.FLOPPY, "D2", FLOPPIES, boots = false,
        hasLight = true, takesWriteProtect = true, maxBytes = MAX_BYTES, filePrefix = "_d2", unnamedFile = "disk2.dsk"
    )

    /** AppleWin maps the slot 7 card's ROM at start-up only, so a hard disk put in later needs a restart. */
    val HD = MediaSlot(
        SlotId(7), MediaKind.HARD_DISK, "HD", DiskFormats.HARD_DISKS,
        boots = true, onlyAtStart = true, hasLight = false, takesWriteProtect = false, maxBytes = MAX_BYTES,
        filePrefix = "_hd", unnamedFile = "disk.hdv"
    )

    val ALL = listOf(D1, D2, HD)

    /** The largest file any of the drives takes: for a disk read with no drive in view (the library, a download). */
    val LARGEST_DISK_BYTES = ALL.maxOf { it.maxBytes }
}
