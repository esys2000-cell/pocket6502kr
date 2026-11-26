package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId

/**
 * The Amiga's drives (SHARED_MODULES_DESIGN.md 17.2): DF0, the internal
 * floppy drive, where the core swaps disks during play; DF1, the external
 * one most owners had, which PUAE fills only at a start (its multidrive
 * list); and HD, the A1200's hard drive, for a WHDLoad game
 * (WHDLOAD_DESIGN.md). DF2 and DF3 aren't offered: few games used them.
 * `.ipf` needs CAPSImage, whose licence is non-commercial, so it isn't taken.
 */
object AmigaSlots {
    /** Floppy images: plain, gzipped and DiskMasher-packed. */
    val DISKS = setOf("adf", "adz", "dms")

    /** A WHDLoad game: its folder, slave and files in an LHA archive. */
    val WHDLOAD_GAMES = setOf("lha")

    /** Every file the Amiga takes. */
    val FORMATS = DISKS + WHDLOAD_GAMES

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

    /**
     * A WHDLoad game ([AmigaWhdload]), mounted read-only as the A1200's DH0,
     * as PUAE gives an archive: it goes in at a start. Only a model that
     * runs WHDLoad has it ([AmigaCoreModel.runsWhdload]).
     */
    val HD = MediaSlot(
        SlotId(32), MediaKind.HARD_DISK, "HD", WHDLOAD_GAMES, boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = LARGEST_GAME_BYTES, filePrefix = "_amiga_hd", unnamedFile = "game.lha"
    )

    /** The biggest WHDLoad game taken: CD32 conversions run to a few hundred MB. */
    const val LARGEST_GAME_BYTES = 512L * 1024 * 1024

    /** Every drive of the family's models. */
    val ALL = listOf(DF0, DF1, HD)

    /** [core]'s drives: the floppies, and the hard drive where it runs WHDLoad. */
    fun of(core: AmigaCoreModel): List<MediaSlot> = if (core.runsWhdload) ALL else listOf(DF0, DF1)
}
