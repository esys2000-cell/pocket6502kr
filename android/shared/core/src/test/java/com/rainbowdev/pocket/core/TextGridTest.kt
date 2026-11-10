package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextGridTest {

    /** A 40 × 24 text screen with [lines] at rows from [at], shown at [area]. */
    private fun grid(at: Int, vararg lines: String, area: ScreenArea = ScreenArea.WHOLE, prompts: String = "]") =
        TextGrid(40, 24, 0, List(24) { row -> lines.getOrElse(row - at) { "" }.padEnd(40) }, area, prompts)

    @Test
    fun tapPicksTheWordUnderTheFinger() {
        val text = grid(3, "YOU SEE A BRASS LANTERN HERE.")
        // "LANTERN" starts at column 16; row 3 of 24.
        assertEquals("lantern", text.wordAt(x = 18.5f / 40, y = 3.5f / 24))
        assertEquals("brass", text.wordAt(x = 12f / 40, y = 3.5f / 24))
        assertNull(text.wordAt(x = 35f / 40, y = 3.5f / 24))   // blank
    }

    @Test
    fun aTapTakesCommandsWholeButNotTheirPunctuation() {
        val text = grid(0, "]PR#6 CALL -151 $300 D1 LAMP. (OK) ...")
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
    fun onlyTheFamilysPromptsAreDropped() {
        fun first(prompts: String) = grid(0, "]LIST >RUN", prompts = prompts).let {
            listOf(it.wordAt(x = 1.5f / 40, y = 0.5f / 24), it.wordAt(x = 7.5f / 40, y = 0.5f / 24))
        }
        assertEquals(listOf("list", "run"), first("]>"))
        assertEquals(listOf("]list", ">run"), first(""))
    }

    @Test
    fun aTapOnTheSpaceNextToAWordStillFindsIt() {
        val text = grid(0, "OPEN DOOR")
        assertEquals("open", text.wordAt(x = 4.5f / 40, y = 0.5f / 24))
    }

    @Test
    fun onlyTheRowsFromItsFirstHaveText() {
        val text = TextGrid(40, 24, firstRow = 20, rows = listOf("IT IS DARK.", "", "", ""))
        assertEquals("IT IS DARK.", text.line(20))
        assertEquals("", text.line(5))
        assertEquals("dark", text.wordAt(x = 7f / 40, y = 20.5f / 24))
        assertNull(text.wordAt(x = 7f / 40, y = 5f / 24))   // the picture
    }

    @Test
    fun aTapFindsItsRowOnAScreenOfAnyHeight() {
        // A C64's 25 rows: row 24 is the last, below where a 24-row screen ends.
        val text = TextGrid(40, 25, 0, List(25) { if (it == 24) "READY." else "" })
        assertEquals("ready", text.wordAt(x = 2.5f / 40, y = 24.5f / 25))
    }

    @Test
    fun allTheWordsOnTheScreen() {
        val text = grid(3, "YOU SEE A BRASS LANTERN. A LANTERN!")
        assertEquals(listOf("you", "see", "brass", "lantern"), text.words())
    }

    @Test
    fun aTapIsReadInsideTheScreensArea() {
        // The screen in the right half of the picture.
        val text = grid(0, "LAMP", area = ScreenArea(0.5f, 0f, 1f, 1f))
        assertNull("left half is outside the screen", text.wordAt(0.01f, 0.01f))
        assertEquals("lamp", text.wordAt(0.51f, 0.01f))
    }
}
