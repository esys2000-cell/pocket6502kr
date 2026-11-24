package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.libretro.KeyStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Amiga's keys as Amiberry reads them ([AmigaKeyboard], [AmigaKeys], [AmigaPaste]). */
class AmigaKeyboardTest {
    @Test
    fun aLetterKeyIsTheKeyAloneWhichTypesTheSmallLetter() {
        assertEquals("the strips name letters by capital; the key itself, no SHIFT", KeyStroke(Retrok.A), AmigaKeyboard.strokeFor("A"))
        assertEquals("a paste's capital is SHIFT and the letter",
            KeyStroke(Retrok.A, Retrok.LSHIFT), AmigaKeyTable.TYPING.strokes['A'.code])
        assertEquals(KeyStroke(Retrok.A), AmigaKeyTable.TYPING.strokes['a'.code])
    }

    @Test
    fun theAmigasOwnKeysAreThePcKeysAmiberryReadsAsThem() {
        assertEquals("HELP is Page Down in Amiberry's keymap", KeyStroke(Retrok.PAGEDOWN), AmigaKeyboard.strokeFor("HELP"))
        assertEquals("the Amiga keys are the Windows keys", KeyStroke(Retrok.LSUPER), AmigaKeyboard.strokeFor("LAMIGA"))
        assertEquals(KeyStroke(Retrok.RSUPER), AmigaKeyboard.strokeFor("RAMIGA"))
        assertEquals("DEL is the Amiga's delete; BACKSPACE the key left of it", KeyStroke(Retrok.DELETE), AmigaKeyboard.strokeFor("DELETE"))
        assertEquals(KeyStroke(Retrok.BACKSPACE), AmigaKeyboard.strokeFor("DEL"))
        assertEquals(KeyStroke(Retrok.F1 + 9), AmigaKeyboard.strokeFor("F10"))
    }

    @Test
    fun everyKeyOnScreenPressesAKey() {
        val missing = AmigaKeys.rows.flatten().map { it.action }.filter { AmigaKeyboard.strokeFor(it) == null }
        assertEquals("keys with no Amiga key behind them", emptyList<String>(), missing)
    }

    @Test
    fun everyStripCellIsAKeyOrEmpty() {
        for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            val cells = AmigaKeys.split(layer, left, LetterLayout.ALPHABET)
            assertTrue("$layer ${if (left) "left" else "right"}: $cells",
                cells.all { it == NONE || AmigaKeyboard.strokeFor(it) != null })
        }
    }

    @Test
    fun aPasteTypesWhatTheKeysCanAndNothingElse() {
        val typed = AmigaPaste.read("dir df0:", 0, switchOn = false) as PasteRead.Keys
        assertEquals(listOf('d'.code.toByte()), typed.codes)
        assertTrue("£ isn't on a US A500", AmigaPaste.read("£", 0, false) is PasteRead.Untypable)
        assertNotNull("a new line is RETURN", AmigaKeyTable.TYPING.strokes[AmigaKeyTable.NEWLINE].key.takeIf { it == Retrok.RETURN })
        assertNull(AmigaKeyboard.strokeFor("£"))
    }
}
