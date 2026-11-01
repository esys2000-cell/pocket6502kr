package com.pocket6502.words

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppleTextScreenTest {

    /** A 40-column screen in [flags] mode with [lines] at rows from [at], normal (high-bit) text. */
    private fun screen(flags: Int, at: Int, vararg lines: String): IntArray {
        val raw = IntArray(2 + 24 * 40) { 0xA0 }
        raw[0] = flags
        raw[1] = 40
        lines.forEachIndexed { i, line ->
            line.forEachIndexed { x, c -> raw[2 + (at + i) * 40 + x] = c.code or 0x80 }
        }
        return raw
    }

    @Test
    fun tapPicksTheWordUnderTheFinger() {
        val text = AppleTextScreen.from(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."))!!
        // "LANTERN" starts at column 16; row 3 of 24.
        assertEquals("lantern", text.wordAt(x = 18.5f / 40, y = 3.5f / 24))
        assertEquals("brass", text.wordAt(x = 12f / 40, y = 3.5f / 24))
        assertNull(text.wordAt(x = 35f / 40, y = 3.5f / 24))   // blank
    }

    @Test
    fun aTapTakesCommandsWholeButNotTheirPunctuation() {
        val text = AppleTextScreen.from(screen(1, 0, "]PR#6 CALL -151 $300 D1 LAMP. (OK) ..."))!!
        fun at(column: Int) = text.wordAt(x = (column + 0.5f) / 40, y = 0.5f / 24)
        assertEquals("pr#6", at(2))
        assertEquals("call", at(7))
        assertEquals("-151", at(12))
        assertEquals("$300", at(16))
        assertEquals("d1", at(21))
        assertEquals("lamp", at(25))
        assertEquals("ok", at(31))
        assertNull(at(36))   // only dots
    }

    @Test
    fun aTapOnTheSpaceNextToAWordStillFindsIt() {
        val text = AppleTextScreen.from(screen(1, 0, "OPEN DOOR"))!!
        assertEquals("open", text.wordAt(x = 4.5f / 40, y = 0.5f / 24))
    }

    @Test
    fun mixedModeOnlyReadsTheFourLinesUnderThePicture() {
        val text = AppleTextScreen.from(screen(2, 20, "IT IS DARK."))!!
        assertEquals(20, text.firstRow)
        assertEquals("dark", text.wordAt(x = 7f / 40, y = 20.5f / 24))
        assertNull(text.wordAt(x = 7f / 40, y = 5f / 24))   // the picture
    }

    @Test
    fun graphicsOnlyHasNoText() {
        assertNull(AppleTextScreen.from(screen(0, 0, "IGNORED")))
        assertNull(AppleTextScreen.from(null))
    }

    @Test
    fun inverseAndFlashingReadAsLetters() {
        assertEquals('A', AppleTextScreen.char(0x01))   // inverse A
        assertEquals('A', AppleTextScreen.char(0x41))   // flashing A
        assertEquals('A', AppleTextScreen.char(0xC1))   // normal A
        assertEquals('a', AppleTextScreen.char(0xE1))   // IIe lower case
        assertEquals(' ', AppleTextScreen.char(0xA0))
    }

    @Test
    fun allTheWordsOnTheScreen() {
        val text = AppleTextScreen.from(screen(1, 3, "YOU SEE A BRASS LANTERN. A LANTERN!"))!!
        assertEquals(listOf("you", "see", "brass", "lantern"), text.words())
    }
}
