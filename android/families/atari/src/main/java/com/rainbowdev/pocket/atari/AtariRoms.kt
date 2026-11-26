package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.roms.RomKind
import com.rainbowdev.pocket.roms.RomMatch
import com.rainbowdev.pocket.roms.RomNeed
import com.rainbowdev.pocket.roms.RomSpec

/**
 * Atari's own OS and BASIC, under the names they're usually found by
 * (SHARED_MODULES_DESIGN.md 15.11). All optional: without them the Atari
 * runs on AltirraOS and Altirra BASIC, built into the core. With them, the
 * core takes each model's own by its checksum (atari800's `sysrom.c`):
 * OS B on an American 400/800, OS A on a European one, revision 2 on the
 * 800XL, revision 3 on the 130XE, each falling back to the others there.
 * A game can choose its OS ([AtariOs]): Atari's (the OS ROMs are that
 * choice) or the AltirraOS built in (their stand-in).
 */
object AtariRoms {
    private val ORIGINALS = AtariModel.on(AtariCoreModel.ORIGINAL_800)
    private val XL_XE = AtariModel.on(AtariCoreModel.XL_800) + AtariModel.on(AtariCoreModel.XE_130)
    private val OS = RomNeed.Optional(AtariOs.ALTIRRA)

    val OS_B = RomSpec(
        canonicalName = "ATARIOSB.ROM", match = RomMatch.image(10_240, "63973d5e86b1ae5b6fca5b119a7f7589e817e19acc3ca54e54462c9dfb619e73"),
        models = ORIGINALS, usage = "400/800 · OS B", kind = RomKind.MACHINE, need = OS, choice = AtariOs.ATARI
    )
    val OS_A_PAL = RomSpec(
        canonicalName = "ATARIOSA.ROM", match = RomMatch.image(10_240, "eac2e609e9d1f4bbb37081182604502d9d9bdf4112103fd7ab53b99d46a6c61c"),
        models = ORIGINALS, usage = "400/800 · OS A PAL", kind = RomKind.MACHINE, need = OS, choice = AtariOs.ATARI
    )
    val XL_OS = RomSpec(
        canonicalName = "ATARIXL.ROM", match = RomMatch.image(16_384, "a77050b2d81db2d11eaa3dbafd8ec2531b478abcc3bcc4b0d846b634e885edb1"),
        models = XL_XE, usage = "800XL · OS REV 2", kind = RomKind.MACHINE, need = OS, choice = AtariOs.ATARI
    )
    val XE_OS = RomSpec(
        canonicalName = "ATARIXE.ROM", match = RomMatch.image(16_384, "942b8038a8b88f4914bd624ce107835058ddaa7c85ce9d431c667e5813ff4ffb"),
        models = XL_XE, usage = "130XE · OS REV 3", kind = RomKind.MACHINE, need = OS, choice = AtariOs.ATARI
    )
    val BASIC = RomSpec(
        canonicalName = "ATARIBAS.ROM", match = RomMatch.image(8_192, "4988cb41121921f997ab17a59dd1909fece9273699eba0c6fbaafae104aa27b0"),
        models = AtariModel.entries.toSet(), usage = "BASIC REV C", kind = RomKind.MACHINE, need = RomNeed.Optional("ALTIRRA BASIC")
    )

    val catalog = RomCatalog(listOf(OS_B, OS_A_PAL, XL_OS, XE_OS, BASIC))
}
