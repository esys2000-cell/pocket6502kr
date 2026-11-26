package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.roms.RomValidationState
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The Kickstarts' sizes and SHA-256s ([AmigaRoms]) against the user's own
 * copies (roms/amiga; skipped without): each found as its model's, Kickstart
 * 1.3 stored twice over too, and a Kickstart for another Amiga not taken.
 */
class AmigaRomsTest {
    private val roms = File(System.getProperty("pocket.amiga.roms").orEmpty())

    private fun rom(name: String): File = File(roms, name).also { assumeTrue("no $it (the user's own; roms/amiga)", it.isFile) }

    @Test
    fun kickstart13StoredTwiceOverIsTheA500s() {
        assertEquals(RomValidationState.VALID, RomCatalog.validate(rom("kick13.rom"), AmigaRoms.KICKSTART_13))
    }

    @Test
    fun kickstart31ForTheA1200IsTheA1200s() {
        assertEquals(RomValidationState.VALID, RomCatalog.validate(rom("kick31.rom"), AmigaRoms.KICKSTART_31_A1200))
    }

    @Test
    fun kickstart31ForTheA500AndA600IsntTheA1200s() {
        assertEquals("the same size, other contents", RomValidationState.INVALID_HASH,
            RomCatalog.validate(rom("kick31-a500-a600.rom"), AmigaRoms.KICKSTART_31_A1200))
    }
}
