package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.libretro.KeyStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Pasted text as the Atari types it ([AtariPaste], [AtariKeyTable.TYPING], [AtariStartKeyboard]). */
class AtariPasteTest {
    private fun keys(paste: AtariPaste, text: String) = (text.indices).map { paste.read(text, it, switchOn = false) }

    @Test
    fun withTheCapsOnEveryLetterTypesAsACapital() {
        val read = keys(AtariPaste(capitals = true), "Ab")
        assertEquals(listOf(PasteRead.Keys(listOf(65), 1, "A"), PasteRead.Keys(listOf(98), 1, "B")), read)
    }

    @Test
    fun withTheCapsOffALetterTypesAsWritten() {
        val read = keys(AtariPaste(capitals = false), "Ab")
        assertEquals(listOf(PasteRead.Keys(listOf(65), 1, "A"), PasteRead.Keys(listOf(98), 1, "b")), read)
    }

    @Test
    fun aCharacterTheKeysDontTypeIsntTyped() {
        assertEquals(PasteRead.Untypable('~'.code), AtariPaste(capitals = false).read("~", 0, switchOn = false))
        assertEquals(PasteRead.Untypable('{'.code), AtariPaste(capitals = false).read("{", 0, switchOn = false))
    }

    @Test
    fun eachCodeIsTypedWithTheAtarisKeys() {
        val table = AtariKeyTable.TYPING.strokes
        assertEquals("a small letter: its key", KeyStroke(Retrok.A), table['a'.code])
        assertEquals("a capital: SHIFT", KeyStroke(Retrok.A, Retrok.LSHIFT), table['A'.code])
        assertEquals(KeyStroke(Retrok.ZERO + 1, Retrok.LSHIFT), table['!'.code])
        assertEquals("the end of line: RETURN", KeyStroke(Retrok.RETURN), table[AtariKeyTable.EOL])
        assertEquals(AtariKeyTable.EOL.toByte(), AtariPaste(capitals = true).newline)
        assertEquals("three rows of 38", 114, AtariPaste(capitals = true).maxLineLength)
    }

    @Test
    fun theKeyboardIsAsTheOssCapsLockHasIt() {
        val memory = AtariMemory()
        memory.ram[0x2BE] = 0x40
        val capitals = checkNotNull(AtariStartKeyboard.now(memory))
        assertEquals(LetterCase.CAPITALS, capitals.unshiftedLetters)
        assertEquals("CAPS lit while it types capitals", setOf(AtariKeyboard.CAPS), capitals.lit)
        assertSame("the same until it changes", capitals, AtariStartKeyboard.now(memory))
        memory.ram[0x2BE] = 0
        val small = checkNotNull(AtariStartKeyboard.now(memory))
        assertEquals(LetterCase.SMALL, small.unshiftedLetters)
        assertEquals("and dark while it types small letters", emptySet<String>(), small.lit)
    }
}
