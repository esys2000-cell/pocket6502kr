package com.pocket6502.core

import com.pocket6502.disk.DiskFormats

/** The Apple II's drives: D1 and D2 (the floppies in slot 6) and the hard disk in slot 7. */
object AppleSlots {
    private val FLOPPIES = DiskFormats.DISKS - DiskFormats.HARD_DISKS

    val D1 = MediaSlot(
        SlotId(1), MediaKind.FLOPPY, "D1", FLOPPIES, boots = true,
        hasLight = true, takesWriteProtect = true, filePrefix = "_d1", unnamedFile = "disk1.dsk"
    )
    val D2 = MediaSlot(
        SlotId(2), MediaKind.FLOPPY, "D2", FLOPPIES, boots = false,
        hasLight = true, takesWriteProtect = true, filePrefix = "_d2", unnamedFile = "disk2.dsk"
    )

    /** AppleWin maps the slot 7 card's ROM at start-up only, so a hard disk put in later needs a restart. */
    val HD = MediaSlot(
        SlotId(7), MediaKind.HARD_DISK, "HD", DiskFormats.HARD_DISKS,
        boots = true, onlyAtStart = true, hasLight = false, takesWriteProtect = false,
        filePrefix = "_hd", unnamedFile = "disk.hdv"
    )

    val ALL = listOf(D1, D2, HD)
}
