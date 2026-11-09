package com.rainbowdev.pocket.input

import com.pocket6502.input.AppleText
import com.rainbowdev.pocket.core.PasteEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasteTextTest {
    private fun typed(p: PreparedPaste) = String(p.keys.map { it.toInt().toChar() }.toCharArray())

    @Test
    fun lineEndingsBecomeReturn() {
        val p = PasteText.prepare("10 HOME\r\n20 END\n30 REM\r", uppercase = false, AppleText)
        assertEquals("10 HOME\r20 END\r30 REM\r", typed(p))
        assertEquals(3, p.lineCount)
    }

    @Test
    fun lastLineWithoutBreakStillCounts() {
        val p = PasteText.prepare("PRINT 1\nPRINT 2", uppercase = false, AppleText)
        assertEquals(2, p.lineCount)
        assertEquals(listOf("PRINT 1", "PRINT 2"), p.previewLines)
    }

    @Test
    fun uppercaseOnlyWhenAsked() {
        assertEquals("PRINT \"HI\"", typed(PasteText.prepare("print \"hi\"", uppercase = true, AppleText)))
        assertEquals("print \"hi\"", typed(PasteText.prepare("print \"hi\"", uppercase = false, AppleText)))
    }

    @Test
    fun smartPunctuationIsConvertedAndCounted() {
        val p = PasteText.prepare("\u201CHI\u201D \u2014 IT\u2019S\tOK\u2026", uppercase = false, AppleText)
        assertEquals("\"HI\" - IT'S OK...", typed(p))
        assertEquals(6, p.convertedCount)
        assertEquals(0, p.droppedCount)
    }

    @Test
    fun untypeableCharactersAreDropped() {
        val p = PasteText.prepare("A\u00E9B\uD83D\uDE00C\uFEFF", uppercase = false, AppleText)
        assertEquals("ABC", typed(p))
        assertEquals(2, p.droppedCount)
    }

    @Test
    fun longLinesAreReported() {
        val long = "X".repeat(AppleText.MAX_LINE_LENGTH + 1)
        val ok = "Y".repeat(AppleText.MAX_LINE_LENGTH)
        val p = PasteText.prepare("$ok\n$long\nZ", uppercase = false, AppleText)
        assertEquals(listOf(2), p.longLines)
    }

    @Test
    fun emptyTextHasNoLines() {
        val p = PasteText.prepare("", uppercase = true, AppleText)
        assertEquals(0, p.charCount)
        assertEquals(0, p.lineCount)
    }

    @Test
    fun previewIsCappedAndEveryByteIsSevenBit() {
        val p = PasteText.prepare((1..20).joinToString("\n") { "$it REM" }, uppercase = true, AppleText)
        assertEquals(PasteText.PREVIEW_LINES, p.previewLines.size)
        assertTrue(p.keys.all { it in 0x0d..0x7e })
    }

    /** Capitals only, a newline of its own and short lines: not the Apple's rules. */
    private val otherMachine = object : PasteEncoder {
        override val maxLineLength = 4
        override val newline: Byte = 0x7F
        override fun key(c: Char): Byte? = if (c in 'A'..'Z' || c == ' ') (c.code + 0x80 - 0x100).toByte() else null
    }

    @Test
    fun theMachinesEncoderDecidesTheKeysAndTheLineLength() {
        val p = PasteText.prepare("AB c\u2014\nABCDE\n", uppercase = false, otherMachine)
        assertEquals(listOf("AB ", "ABCDE"), p.previewLines)
        assertEquals("c and a dash it can't type", 2, p.droppedCount)
        assertEquals(listOf(2), p.longLines)
        val expected = "AB ".map { (it.code + 0x80 - 0x100).toByte() } + 0x7F.toByte() +
            "ABCDE".map { (it.code + 0x80 - 0x100).toByte() } + 0x7F.toByte()
        assertEquals(expected, p.keys.toList())
    }
}
