package com.pocket6502.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasteTextTest {
    private fun typed(p: PreparedPaste) = String(p.keys.map { it.toInt().toChar() }.toCharArray())

    @Test
    fun lineEndingsBecomeReturn() {
        val p = PasteText.prepare("10 HOME\r\n20 END\n30 REM\r", uppercase = false)
        assertEquals("10 HOME\r20 END\r30 REM\r", typed(p))
        assertEquals(3, p.lineCount)
    }

    @Test
    fun lastLineWithoutBreakStillCounts() {
        val p = PasteText.prepare("PRINT 1\nPRINT 2", uppercase = false)
        assertEquals(2, p.lineCount)
        assertEquals(listOf("PRINT 1", "PRINT 2"), p.previewLines)
    }

    @Test
    fun uppercaseOnlyWhenAsked() {
        assertEquals("PRINT \"HI\"", typed(PasteText.prepare("print \"hi\"", uppercase = true)))
        assertEquals("print \"hi\"", typed(PasteText.prepare("print \"hi\"", uppercase = false)))
    }

    @Test
    fun smartPunctuationIsConvertedAndCounted() {
        val p = PasteText.prepare("\u201CHI\u201D \u2014 IT\u2019S\tOK\u2026", uppercase = false)
        assertEquals("\"HI\" - IT'S OK...", typed(p))
        assertEquals(6, p.convertedCount)
        assertEquals(0, p.droppedCount)
    }

    @Test
    fun untypeableCharactersAreDropped() {
        val p = PasteText.prepare("A\u00E9B\uD83D\uDE00C\uFEFF", uppercase = false)
        assertEquals("ABC", typed(p))
        assertEquals(2, p.droppedCount)
    }

    @Test
    fun longLinesAreReported() {
        val long = "X".repeat(PasteText.MAX_LINE_LENGTH + 1)
        val ok = "Y".repeat(PasteText.MAX_LINE_LENGTH)
        val p = PasteText.prepare("$ok\n$long\nZ", uppercase = false)
        assertEquals(listOf(2), p.longLines)
    }

    @Test
    fun emptyTextHasNoLines() {
        val p = PasteText.prepare("", uppercase = true)
        assertEquals(0, p.charCount)
        assertEquals(0, p.lineCount)
    }

    @Test
    fun previewIsCappedAndEveryByteIsSevenBit() {
        val p = PasteText.prepare((1..20).joinToString("\n") { "$it REM" }, uppercase = true)
        assertEquals(PasteText.PREVIEW_LINES, p.previewLines.size)
        assertTrue(p.keys.all { it in 0x0d..0x7e })
    }
}
