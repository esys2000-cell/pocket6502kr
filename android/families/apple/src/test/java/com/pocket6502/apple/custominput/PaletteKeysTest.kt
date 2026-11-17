package com.pocket6502.apple.custominput

import com.pocket6502.apple.input.AppleKeyboardFamily
import com.rainbowdev.pocket.controls.PaletteKeyMode
import com.rainbowdev.pocket.controls.paletteKeysFor
import com.rainbowdev.pocket.core.KeyDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PaletteKeysTest {

    /** The NORMAL page's tiles, built from the Apple's keyboard the way the editor does. */
    private fun regularKeys(family: AppleKeyboardFamily): List<KeyDef> = family.keys.paletteKeys
        .filter { family.actions.metadata(it.action)?.belongsInSpecialPalette == false }

    /** Every character any KEYS page offers; SPC is a special key, so space is added here. */
    private fun offeredCharacters(family: AppleKeyboardFamily): Set<Char> {
        val regular = regularKeys(family)
        return PaletteKeyMode.entries
            .flatMap { paletteKeysFor(it, regular, family) }
            .mapNotNull { key -> key.action.singleOrNull() }
            .toSet() + ' '
    }

    @Test
    fun iieOffersEveryPrintableCharacter() {
        val offered = offeredCharacters(AppleKeyboardFamily.APPLE_IIE)
        // Lowercase letters come from the letter keys with CAPS off, so they don't need tiles.
        val missing = (0x20..0x7e).map { it.toChar() }.filterNot { it in 'a'..'z' || it in offered }
        assertEquals("printable characters with no palette tile", emptyList<Char>(), missing)
    }

    @Test
    fun theBacktickIsOnTheIIesNormalPageOnlyAndTildeOnItsShiftPage() {
        val iie = AppleKeyboardFamily.APPLE_IIE
        val iieNormal = paletteKeysFor(PaletteKeyMode.NORMAL, regularKeys(iie), iie)
        assertEquals("`", iieNormal.single { it.action == "`" }.text)

        // SHIFT keeps only shifted characters: ~ (as ⇧`) but not ` itself.
        val iieShift = paletteKeysFor(PaletteKeyMode.SHIFT, regularKeys(iie), iie)
        assertEquals("⇧`", iieShift.single { it.action == "~" }.text)
        assertFalse(iieShift.any { it.action == "`" })

        // The Apple II and II+ keyboards had no ` key.
        val ii = AppleKeyboardFamily.APPLE_II
        val iiPages = PaletteKeyMode.entries.flatMap { paletteKeysFor(it, regularKeys(ii), ii) }.map { it.action }
        assertFalse("`" in iiPages || "~" in iiPages)
    }
}
