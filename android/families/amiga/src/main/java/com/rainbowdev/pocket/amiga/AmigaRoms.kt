package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.roms.RomImage
import com.rainbowdev.pocket.roms.RomKind
import com.rainbowdev.pocket.roms.RomMatch
import com.rainbowdev.pocket.roms.RomSpec

/**
 * Each Amiga's Kickstart, required (SHARED_MODULES_DESIGN.md 17.2, AM-b):
 * no stand-in, as AROS boots its own screen and few games. Found in the
 * ROM folder by its contents, whatever its name; a start copies only the
 * model's own to the core ([AmigaCoreModel.kickstart]): a 68020 Kickstart
 * on the A500 stops the machine. Both TVs' models of a machine take the
 * same Kickstart: the video chip set the standard, not the ROM.
 */
object AmigaRoms {
    /** Kickstart 1.3 (rev 34.5), CRC32 c4f0f55f, as UAE's ROM table has it. */
    val KICKSTART_13 = RomSpec(
        canonicalName = "kick13.rom",
        match = RomMatch.Images(listOf(
            RomImage(262_144, "ee05862d8102a08436ac4056da7d549db31625c7d47b24dfb7b3c9a5c113ca53"),
            // As many copies are: its 256 KB twice over, the size of the A500's ROM socket.
            RomImage(524_288, "1d68ba18412501d2a4b307a0a632b94a50b839c2c7c5ff2df6de2c38b99a921f")
        )),
        models = AmigaModel.on(AmigaCoreModel.A500), usage = "A500 · KICKSTART 1.3", kind = RomKind.MACHINE
    )

    /** Kickstart 3.1 for the A1200 (rev 40.68), CRC32 1483a091. */
    val KICKSTART_31_A1200 = RomSpec(
        canonicalName = "kick31.rom", match = RomMatch.image(524_288, "6d43840d4099a74170ea0f0425b6257c3891ebcaa39c4d1840075a9ab22b5707"),
        models = AmigaModel.on(AmigaCoreModel.A1200), usage = "A1200 · KICKSTART 3.1", kind = RomKind.MACHINE
    )

    val catalog = RomCatalog(listOf(KICKSTART_13, KICKSTART_31_A1200))
}
