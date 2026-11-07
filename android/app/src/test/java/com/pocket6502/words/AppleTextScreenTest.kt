package com.pocket6502.words

import com.pocket6502.core.KegsBridge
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

    /** The IIgs's picture: the 560 × 400 screen at (72, 32) of a 704 × 462 frame. */
    private val iigs = KegsBridge.screenAreaFor(showBorder = true)

    @Test
    fun theIigsScreenIsTheCentredTextAreaOfKegsFrame() {
        assertEquals(ScreenArea(72f / 704, 32f / 462, 632f / 704, 432f / 462), iigs)
    }

    @Test
    fun withTheBorderHiddenTheTextFillsTheHeightCentredIn640() {
        val noBorder = KegsBridge.screenAreaFor(showBorder = false)
        assertEquals(ScreenArea(40f / 640, 0f, 600f / 640, 1f), noBorder)
        val text = AppleTextScreen.from(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."), noBorder)!!
        // Column c at x 40 + 14c in the 640 × 400 frame; row r at y 16r.
        assertEquals("here", text.wordAt((40f + 14 * 25 + 7) / 640, (16f * 3 + 8) / 400))
    }

    @Test
    fun aTapOnTheIigsPictureFindsTheWordInsideItsBorder() {
        val text = AppleTextScreen.from(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."), iigs)!!
        // A frame pixel x, y as a tap on the picture.
        fun at(px: Float, py: Float) = text.wordAt(px / 704, py / 462)
        // Column c is at frame x 72 + 14c .. 72 + 14c + 13; row r at y 32 + 16r.
        val row3 = 32f + 16 * 3 + 8
        assertEquals("you", at(72f + 14 * 0 + 7, row3))
        assertEquals("lantern", at(72f + 14 * 18 + 7, row3))
        assertEquals("here", at(72f + 14 * 25 + 7, row3))
        // Read across the whole frame (as before), the border's 32 rows push
        // that tap down to row 4, under the text: no word at all.
        val whole = AppleTextScreen.from(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."))!!
        assertNull(whole.wordAt((72f + 14 * 25 + 7) / 704, row3 / 462))
    }

    @Test
    fun aTapOnTheIigsBorderIsNoWord() {
        val text = AppleTextScreen.from(screen(1, 0, "LAMP"), iigs)!!
        assertEquals("lamp", text.wordAt(80f / 704, 40f / 462))
        assertNull(text.wordAt(60f / 704, 40f / 462))     // left border, beside LAMP
        assertNull(text.wordAt(80f / 704, 20f / 462))     // top border, above LAMP
    }
}
