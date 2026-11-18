package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.OrbText
import com.rainbowdev.pocket.core.PasteEncoder
import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.core.PasteSwitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasteTextTest {
    private fun typed(p: PreparedPaste) = String(p.keys.map { it.toInt().toChar() }.toCharArray())

    @Test
    fun lineEndingsBecomeReturn() {
        val p = PasteText.prepare("10 HOME\r\n20 END\n30 REM\r", switchOn = false, OrbText)
        assertEquals("10 HOME\r20 END\r30 REM\r", typed(p))
        assertEquals(3, p.lineCount)
    }

    @Test
    fun lastLineWithoutBreakStillCounts() {
        val p = PasteText.prepare("PRINT 1\nPRINT 2", switchOn = false, OrbText)
        assertEquals(2, p.lineCount)
        assertEquals(listOf("PRINT 1", "PRINT 2"), p.previewLines)
    }

    @Test
    fun uppercaseOnlyWhenAsked() {
        assertEquals("PRINT \"HI\"", typed(PasteText.prepare("print \"hi\"", switchOn = true, OrbText)))
        assertEquals("print \"hi\"", typed(PasteText.prepare("print \"hi\"", switchOn = false, OrbText)))
    }

    @Test
    fun smartPunctuationIsConvertedAndCounted() {
        val p = PasteText.prepare("\u201CHI\u201D \u2014 IT\u2019S\tOK\u2026", switchOn = false, OrbText)
        assertEquals("\"HI\" - IT'S OK...", typed(p))
        assertEquals(6, p.convertedCount)
        assertEquals(0, p.droppedCount)
    }

    @Test
    fun untypeableCharactersAreDropped() {
        val p = PasteText.prepare("A\u00E9B\uD83D\uDE00C\uFEFF", switchOn = false, OrbText)
        assertEquals("ABC", typed(p))
        assertEquals(2, p.droppedCount)
    }

    @Test
    fun longLinesAreReported() {
        val long = "X".repeat(OrbText.MAX_LINE_LENGTH + 1)
        val ok = "Y".repeat(OrbText.MAX_LINE_LENGTH)
        val p = PasteText.prepare("$ok\n$long\nZ", switchOn = false, OrbText)
        assertEquals(listOf(2), p.longLines)
    }

    @Test
    fun emptyTextHasNoLines() {
        val p = PasteText.prepare("", switchOn = true, OrbText)
        assertEquals(0, p.charCount)
        assertEquals(0, p.lineCount)
    }

    @Test
    fun previewIsCappedAndEveryByteIsSevenBit() {
        val p = PasteText.prepare((1..20).joinToString("\n") { "$it REM" }, switchOn = true, OrbText)
        assertEquals(PasteText.PREVIEW_LINES, p.previewLines.size)
        assertTrue(p.keys.all { it in 0x0d..0x7e })
    }

    /** Capitals only, a newline of its own and short lines: not the Orb's rules. */
    private val otherMachine = object : PasteEncoder {
        override val maxLineLength = 4
        override val newline: Byte = 0x7F
        override val switch: PasteSwitch? = null
        override fun read(text: String, at: Int, switchOn: Boolean): PasteRead {
            val c = text[at]
            return if (c in 'A'..'Z' || c == ' ') PasteRead.Keys(listOf((c.code + 0x80 - 0x100).toByte()), 1, c.toString()) else PasteRead.Untypable.at(text, at)
        }
    }

    @Test
    fun theMachinesEncoderDecidesTheKeysAndTheLineLength() {
        val p = PasteText.prepare("AB c\u2014\nABCDE\n", switchOn = false, otherMachine)
        assertEquals(listOf("AB ", "ABCDE"), p.previewLines)
        assertEquals("c and a dash it can't type", 2, p.droppedCount)
        assertEquals(listOf(2), p.longLines)
        val expected = "AB ".map { (it.code + 0x80 - 0x100).toByte() } + 0x7F.toByte() +
            "ABCDE".map { (it.code + 0x80 - 0x100).toByte() } + 0x7F.toByte()
        assertEquals(expected, p.keys.toList())
    }

    /** Reads `{X}` as one key, X; knows no `{ZZ}`: a machine whose listings write codes. */
    private val codedMachine = object : PasteEncoder {
        override val maxLineLength = 40
        override val newline: Byte = 0x0D
        override val switch: PasteSwitch? = null
        override fun read(text: String, at: Int, switchOn: Boolean): PasteRead = when {
            text.startsWith("{ZZ}", at) -> PasteRead.Unknown("{ZZ}")
            text.startsWith("{X}", at) -> PasteRead.Keys(listOf(0x58), 3, "{X}")
            text[at] in ' '..'~' -> PasteRead.Keys(listOf(text[at].code.toByte()), 1, text[at].toString())
            else -> PasteRead.Untypable.at(text, at)
        }
    }

    @Test
    fun aCodeIsOnePieceShownAsWrittenAndAnUnknownOneIsNamedOnce() {
        val p = PasteText.prepare("A{X}B{ZZ}{ZZ}C", switchOn = false, codedMachine)
        assertEquals("AXBC", typed(p))
        assertEquals(listOf("A{X}BC"), p.previewLines)
        assertEquals(listOf("{ZZ}"), p.unknownCodes)
        assertEquals(0, p.droppedCount)
    }

    @Test
    fun aLookalikeTheMachineCantTypeIsDroppedNotConverted() {
        // An ellipsis is "...": the machine types dots, so it's converted; otherMachine can't.
        val p = PasteText.prepare("A\u2026", switchOn = false, otherMachine)
        assertEquals("A".map { (it.code + 0x80 - 0x100).toByte() }, p.keys.toList())
        assertEquals(0, p.convertedCount)
        assertEquals(1, p.droppedCount)
    }
}
