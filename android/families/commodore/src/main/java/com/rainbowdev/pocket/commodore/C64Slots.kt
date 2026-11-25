package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId

/**
 * The C64's drives: disk drive 8, the tape deck and the cartridge port
 * (SHARED_MODULES_DESIGN.md 9.11), and programs. Their numbers are the C64's
 * own device numbers where it has one, so drive 9 can come later as slot 9.
 */
object C64Slots {
    /**
     * The 1541's disks, which the core can swap during play: a nibtools dump
     * ([C64NibblerDump]) too, which VICE runs from a G64 it converts it to.
     * `.d71` and `.d81` need the 1571's and 1581's ROMs.
     */
    val DISKS = setOf("d64", "g64", C64NibblerDump.EXTENSION)

    /** Programs, which VICE puts straight into memory: only ever at the start ([C64Machine]). */
    val PROGRAMS = setOf("prg", "p00")

    /** An EasyFlash cartridge is 1 MB; a long `.tap` runs to several. */
    private const val MAX_BYTES = 16L * 1024 * 1024

    /** The C64's 64 KB, its two-byte load address, and a `.p00`'s 26-byte header. */
    private const val MAX_PROGRAM_BYTES = 0x10000L + 2 + 26

    val DRIVE_8 = MediaSlot(
        SlotId(8), MediaKind.FLOPPY, "8", DISKS, boots = true,
        hasLight = true, takesWriteProtect = true, maxBytes = MAX_BYTES, filePrefix = "_8", unnamedFile = "disk.d64"
    )
    /** Tapes recorded from the real thing, which play on the datasette: they go into it during play too ([C64Machine.tapeDeck]). */
    val TAPE_RECORDINGS = setOf("tap")

    /**
     * A `.tap` is the tape's sound, played on the datasette, and goes into it
     * during play as a cassette does; a `.t64` holds programs, which VICE
     * loads with no tape at all, so only a start takes one.
     */
    val TAPE = MediaSlot(
        SlotId(10), MediaKind.TAPE, "TAPE", TAPE_RECORDINGS + "t64", boots = true, onlyAtStart = true,
        hasLight = true, takesWriteProtect = false, maxBytes = MAX_BYTES, filePrefix = "_tape", unnamedFile = "tape.tap",
        formatBadges = mapOf("t64" to "T64")
    )
    /** A program isn't on a disk: VICE puts it in memory as the machine starts, with no drive in it (decision C4-c, revised). */
    val PROGRAM = MediaSlot(
        SlotId(12), MediaKind.PROGRAM, "PRG", PROGRAMS, boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = MAX_PROGRAM_BYTES, filePrefix = "_prg", unnamedFile = "program.prg"
    )
    /** A cartridge is mapped at power on. */
    val CARTRIDGE = MediaSlot(
        SlotId(11), MediaKind.CARTRIDGE, "CART", setOf("crt"), boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = MAX_BYTES, filePrefix = "_cart", unnamedFile = "cart.crt"
    )

    val ALL = listOf(DRIVE_8, PROGRAM, TAPE, CARTRIDGE)
}
