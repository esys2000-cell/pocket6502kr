package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ScreenArea
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Atari's text as WORDS reads it ([AtariTextScreen]). */
class AtariTextScreenTest {
    private val memory = AtariMemory().apply {
        showing(AtariMemory.graphics0(0x9C40))
        write(0x9C40 + 40, "  READY")
    }

    @Test
    fun aWordIsReadWhereAnticDrawsIt() {
        val text = checkNotNull(AtariTextScreen.read(memory, ScreenArea.WHOLE))
        assertEquals("  READY" + " ".repeat(33), text.line(1))
        // READY's E: column 3 of 40 in the 320 pixels from 8; row 1 of 24 from scanline 24.
        val x = (8 + 3.5f * 8) / 336
        val y = (24 + 1.5f * 8) / 240
        assertEquals("ready", text.wordAt(x, y))
    }

    @Test
    fun smallLettersReadAsTheyAreAndGraphicsAsSpaces() {
        memory.ram[0x9C40] = 'a'.code.toByte()
        memory.ram[0x9C41] = 0x40 // a graphic
        memory.ram[0x9C42] = (0x80 or ('R' - ' ')).toByte() // inverse R
        assertEquals("a R", checkNotNull(AtariTextScreen.read(memory, ScreenArea.WHOLE)).line(0).take(3))
    }
}
