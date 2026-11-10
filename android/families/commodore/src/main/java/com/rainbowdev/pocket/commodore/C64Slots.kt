package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId

/**
 * The C64's drives: disk drive 8, the tape deck and the cartridge port
 * (SHARED_MODULES_DESIGN.md 9.11). Their numbers are the C64's own device
 * numbers where it has one, so drive 9 can come later as slot 9.
 */
object C64Slots {
    /** The 1541's disks, which the core can swap during play. `.d71` and `.d81` need the 1571's and 1581's ROMs. */
    val DISKS = setOf("d64", "g64")

    /** Programs, which VICE puts straight into memory: only ever at the start ([C64Machine]). */
    val PROGRAMS = setOf("prg", "p00")

    /** An EasyFlash cartridge is 1 MB; a long `.tap` runs to several. */
    private const val MAX_BYTES = 16L * 1024 * 1024

    val DRIVE_8 = MediaSlot(
        SlotId(8), MediaKind.FLOPPY, "8", DISKS + PROGRAMS, boots = true,
        hasLight = true, takesWriteProtect = false, maxBytes = MAX_BYTES, filePrefix = "_8", unnamedFile = "disk.d64"
    )
    val TAPE = MediaSlot(
        SlotId(10), MediaKind.TAPE, "TAPE", setOf("t64", "tap"), boots = true, onlyAtStart = true,
        hasLight = true, takesWriteProtect = false, maxBytes = MAX_BYTES, filePrefix = "_tape", unnamedFile = "tape.tap"
    )
    /** A cartridge is mapped at power on. */
    val CARTRIDGE = MediaSlot(
        SlotId(11), MediaKind.CARTRIDGE, "CART", setOf("crt"), boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = MAX_BYTES, filePrefix = "_cart", unnamedFile = "cart.crt"
    )

    val ALL = listOf(DRIVE_8, TAPE, CARTRIDGE)
}
