package com.pocket6502.custominput

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.input.KeyDef
import com.pocket6502.input.AppleKeyboards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteKeysTest {

    /** The NORMAL page's tiles, built from the Apple's keyboard the way the editor does. */
    private fun regularKeys(family: AppleKeyboardFamily): List<KeyDef> = AppleKeyboards.keys(family)
        .filter { KeyActionRegistry.metadata(it.action)?.belongsInSpecialPalette == false }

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
    fun backtickIsLastOnNormalPageForIieOnly() {
        val iieNormal = paletteKeysFor(
            PaletteKeyMode.NORMAL, regularKeys(AppleKeyboardFamily.APPLE_IIE), AppleKeyboardFamily.APPLE_IIE
        ).map { it.action }
        assertEquals("`", iieNormal.last())
        assertEquals(1, iieNormal.count { it == "`" })

        // SHIFT keeps only shifted characters: ~ (as ⇧`) but not ` itself.
        val iieShift = paletteKeysFor(
            PaletteKeyMode.SHIFT, regularKeys(AppleKeyboardFamily.APPLE_IIE), AppleKeyboardFamily.APPLE_IIE
        ).map { it.action }
        assertTrue("~" in iieShift)
        assertFalse("`" in iieShift)

        // The Apple II and II+ keyboards had no ` key.
        val iiNormal = paletteKeysFor(
            PaletteKeyMode.NORMAL, regularKeys(AppleKeyboardFamily.APPLE_II), AppleKeyboardFamily.APPLE_II
        ).map { it.action }
        assertFalse("`" in iiNormal)
    }

    @Test
    fun backtickIsNotAddedTwiceIfTheLayoutHasOne() {
        val withBacktick = regularKeys(AppleKeyboardFamily.APPLE_IIE) + KeyDef(id = "bt", text = "`", action = "`")
        val normal = paletteKeysFor(PaletteKeyMode.NORMAL, withBacktick, AppleKeyboardFamily.APPLE_IIE)
        assertEquals(1, normal.count { it.action == "`" })
    }

    @Test
    fun backtickTileIsLabelledAsItself() {
        val tile = paletteKeysFor(
            PaletteKeyMode.NORMAL, regularKeys(AppleKeyboardFamily.APPLE_IIE), AppleKeyboardFamily.APPLE_IIE
        ).single { it.action == "`" }
        assertEquals("`", tile.text)
        assertTrue(KeyActionRegistry.isSupported("`", AppleKeyboardFamily.APPLE_IIE))
    }
}
