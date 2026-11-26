package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.ScreenArea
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

    private fun decode(raw: IntArray?, area: ScreenArea = ScreenArea.WHOLE) = AppleTextScreen.decode(raw, area)

    @Test
    fun textModeIsAll24Rows() {
        val text = decode(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."))!!
        assertEquals(40, text.columns)
        assertEquals(24, text.screenRows)
        assertEquals(0, text.firstRow)
        assertEquals("YOU SEE A BRASS LANTERN HERE.".padEnd(40), text.line(3))
    }

    @Test
    fun mixedModeOnlyReadsTheFourLinesUnderThePicture() {
        val text = decode(screen(2, 20, "IT IS DARK."))!!
        assertEquals(20, text.firstRow)
        assertEquals("dark", text.wordAt(x = 7f / 40, y = 20.5f / 24))
        assertNull(text.wordAt(x = 7f / 40, y = 5f / 24))   // the picture
    }

    @Test
    fun theBasicPromptsArentPartOfATappedWord() {
        val text = decode(screen(1, 0, "]CATALOG >LIST"))!!
        assertEquals("catalog", text.wordAt(x = 2.5f / 40, y = 0.5f / 24))
        assertEquals("list", text.wordAt(x = 11.5f / 40, y = 0.5f / 24))
    }

    @Test
    fun graphicsOnlyHasNoText() {
        assertNull(decode(screen(0, 0, "IGNORED")))
        assertNull(decode(null))
        assertNull("too short for 24 rows", decode(intArrayOf(1, 40, 0xC1)))
    }

    @Test
    fun inverseAndFlashingReadAsLettersInThePrimarySet() {
        val set = AppleCharacterSet.PRIMARY
        assertEquals('A', set.char(0x01))   // inverse A
        assertEquals('A', set.char(0x41))   // flashing A
        assertEquals('A', set.char(0xC1))   // normal A
        assertEquals('a', set.char(0xE1))   // IIe lower case
        assertEquals(' ', set.char(0xA0))
    }

    /** [text] as the 80-column firmware stores it in inverse: capitals $00–$1F, lower case $60–$7F. */
    private fun inverse(text: String) = text.map { c -> if (c.isLowerCase()) c.code else c.code and 0x3F }

    @Test
    fun anInfocomStatusLineInInverseLowerCaseIsTappedAsItsWords() {
        val raw = screen(1, 0)
        inverse(" West of House").forEachIndexed { x, b -> raw[2 + x] = b }
        raw[0] = 1 or 8 or 16   // text, ALTCHARSET, MouseText (an enhanced IIe)
        val text = decode(raw)!!
        assertEquals("the status line reads as written, not as digits and signs",
            " West of House".padEnd(40), text.line(0))
        assertEquals("west", text.wordAt(x = 2.5f / 40, y = 0.5f / 24))
    }

    @Test
    fun mouseTextIsNoText() {
        val set = AppleCharacterSet.ALTERNATE_WITH_MOUSETEXT
        assertEquals("MouseText's glyphs aren't letters", ' ', set.char(0x41))
        assertEquals('a', set.char(0x61))
        assertEquals('A', set.char(0x01))
    }

    @Test
    fun theOriginalIieAlternateSetHasInverseCapitalsWhereMouseTextWouldBe() {
        val set = AppleCharacterSet.ALTERNATE
        assertEquals('A', set.char(0x41))
        assertEquals('a', set.char(0x61))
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
        val text = decode(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."), noBorder)!!
        // Column c at x 40 + 14c in the 640 × 400 frame; row r at y 16r.
        assertEquals("here", text.wordAt((40f + 14 * 25 + 7) / 640, (16f * 3 + 8) / 400))
    }

    @Test
    fun aTapOnTheIigsPictureFindsTheWordInsideItsBorder() {
        val text = decode(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."), iigs)!!
        // A frame pixel x, y as a tap on the picture.
        fun at(px: Float, py: Float) = text.wordAt(px / 704, py / 462)
        // Column c is at frame x 72 + 14c .. 72 + 14c + 13; row r at y 32 + 16r.
        val row3 = 32f + 16 * 3 + 8
        assertEquals("you", at(72f + 14 * 0 + 7, row3))
        assertEquals("lantern", at(72f + 14 * 18 + 7, row3))
        assertEquals("here", at(72f + 14 * 25 + 7, row3))
        // Read across the whole frame (as before), the border's 32 rows push
        // that tap down to row 4, under the text: no word at all.
        val whole = decode(screen(1, 3, "YOU SEE A BRASS LANTERN HERE."))!!
        assertNull(whole.wordAt((72f + 14 * 25 + 7) / 704, row3 / 462))
    }

    @Test
    fun aTapOnTheIigsBorderIsNoWord() {
        val text = decode(screen(1, 0, "LAMP"), iigs)!!
        assertEquals("lamp", text.wordAt(80f / 704, 40f / 462))
        assertNull(text.wordAt(60f / 704, 40f / 462))     // left border, beside LAMP
        assertNull(text.wordAt(80f / 704, 20f / 462))     // top border, above LAMP
    }
}
