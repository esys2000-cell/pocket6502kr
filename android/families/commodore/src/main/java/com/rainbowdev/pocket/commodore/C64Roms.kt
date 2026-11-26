package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.roms.RomKind
import com.rainbowdev.pocket.roms.RomMatch
import com.rainbowdev.pocket.roms.RomSpec

/**
 * The ROMs the C64s start from, the user's own (never in the app): every
 * model's BASIC, KERNAL and characters, and the disk drive's. The SHA-1s of
 * these files are MAME's for the same chips.
 */
object C64Roms {
    private val ALL_MODELS = C64Model.entries.toSet()

    val BASIC = RomSpec(
        canonicalName = "basic-901226-01.bin",
        match = RomMatch.image(8_192, "89878cea0a268734696de11c4bae593eaaa506465d2029d619c0e0cbccdfa62d"),
        models = ALL_MODELS,
        usage = "C64 · BASIC",
        kind = RomKind.MACHINE
    )
    val KERNAL = RomSpec(
        canonicalName = "kernal-901227-03.bin",
        match = RomMatch.image(8_192, "83c60d47047d7beab8e5b7bf6f67f80daa088b7a6a27de0d7e016f6484042721"),
        models = ALL_MODELS,
        usage = "C64 · KERNAL",
        kind = RomKind.MACHINE
    )
    val CHARACTERS = RomSpec(
        canonicalName = "chargen-901225-01.bin",
        match = RomMatch.image(4_096, "fd0d53b8480e86163ac98998976c72cc58d5dd8eb824ed7b829774e74213b420"),
        models = ALL_MODELS,
        usage = "C64",
        kind = RomKind.CHARACTER
    )
    /** The core makes drive 8 a 1541-II for a `.d64` or `.g64`, so the 1541's own ROM is never read. */
    val DRIVE = RomSpec(
        canonicalName = "dos1541ii-251968-03.bin",
        match = RomMatch.image(16_384, "326c289c38753323d7e8167897447cf61ef35189d82eb8d75210ece949adda7c"),
        models = ALL_MODELS,
        usage = "C64 · DRIVE 8 (1541-II)",
        kind = RomKind.FIRMWARE,
        forSlot = C64Slots.DRIVE_8.id
    )

    val catalog = RomCatalog(listOf(BASIC, KERNAL, CHARACTERS, DRIVE))

    /** Where vice-libretro reads [spec] from, in its system folder: the machine's and the drives' are apart. */
    fun placeOf(spec: RomSpec): String = if (spec.kind == RomKind.FIRMWARE) "vice/DRIVES" else "vice/C64"
}
