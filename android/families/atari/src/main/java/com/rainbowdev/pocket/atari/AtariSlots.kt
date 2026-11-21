package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId

/**
 * The Atari's disk drive D1, its tape recorder, its cartridge slot, and
 * programs (SHARED_MODULES_DESIGN.md 15.11). The core has one drive, D1.
 * `.bin` and `.a52` aren't taken: they're the 5200's cartridges too.
 */
object AtariSlots {
    /** The disks the core swaps during play: single and enhanced density, DCM-packed, and copy-protected `.atx`. */
    val DISKS = setOf("atr", "xfd", "dcm", "atx")

    /** A program (a DOS binary), loaded straight into memory: only ever at the start. */
    val PROGRAMS = setOf("xex", "com")

    /** A tape's records as the recorder plays them: they go into it during play too. */
    val TAPES = setOf("cas")

    /** A `.car` names its type; a raw `.rom` the core types by its size ([AtariLibrary]). */
    val CARTRIDGES = setOf("car", "rom")

    /** Every file the Atari takes, in any slot: what an online library unpacks. */
    val FORMATS = DISKS + PROGRAMS + TAPES + CARTRIDGES

    /** A 1 MB cartridge is the largest the core types; a long tape runs to several. */
    const val LARGEST_BYTES = 16L * 1024 * 1024

    val D1 = MediaSlot(
        SlotId(20), MediaKind.FLOPPY, "D1", DISKS, boots = true,
        hasLight = true, takesWriteProtect = true, maxBytes = LARGEST_BYTES, filePrefix = "_atari_d1", unnamedFile = "disk.atr"
    )
    /**
     * A tape boots only at a start, with START held as the Atari powers on;
     * during play it goes into the recorder as a cassette does ([AtariMachine.tapeDeck]).
     */
    val TAPE = MediaSlot(
        SlotId(21), MediaKind.TAPE, "TAPE", TAPES, boots = true, onlyAtStart = true,
        hasLight = true, takesWriteProtect = false, maxBytes = LARGEST_BYTES, filePrefix = "_atari_tape", unnamedFile = "tape.cas"
    )
    /** A cartridge is mapped at power on. */
    val CARTRIDGE = MediaSlot(
        SlotId(22), MediaKind.CARTRIDGE, "CART", CARTRIDGES, boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = LARGEST_BYTES, filePrefix = "_atari_cart", unnamedFile = "cart.car"
    )
    /** A program isn't on a disk: the core loads it as the machine starts. */
    val PROGRAM = MediaSlot(
        SlotId(23), MediaKind.PROGRAM, "PRG", PROGRAMS, boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = LARGEST_BYTES, filePrefix = "_atari_prg", unnamedFile = "program.xex"
    )

    val ALL = listOf(D1, PROGRAM, TAPE, CARTRIDGE)
}
