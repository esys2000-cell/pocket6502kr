package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.libretro.CoreMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The C64's text screen, read where the VIC-II reads it, from memory as vice-libretro's map has it. */
class C64TextScreenTest {
    /** The RAM, spaces as a cleared screen has, and the "IO" registers, each a 64 KB space; BASIC's screen to start. */
    private val ram = ByteArray(0x10000) { 0x20 }
    private val io = ByteArray(0x10000)
    private val memory = CoreMemory { space, address, size ->
        val bytes = when (space) {
            "" -> ram
            "IO" -> io
            else -> return@CoreMemory null
        }
        bytes.copyOfRange(address.toInt(), address.toInt() + size)
    }

    init {
        vic(control = 0x1B, control2 = 0xC8, pointers = 0x15)
        bank(0)
    }

    private fun vic(control: Int, control2: Int, pointers: Int) {
        io[0xD011] = control.toByte()
        io[0xD016] = control2.toByte()
        io[0xD018] = pointers.toByte()
    }

    /** CIA 2's port A as the KERNAL sets it, its two low lines picking [bank] (3 − their value). */
    private fun bank(bank: Int) {
        io[0xDD00] = (0x94 or (3 - bank)).toByte()
        io[0xDD02] = 0x3F
    }

    private fun put(screen: Int, row: Int, codes: List<Int>) {
        codes.forEachIndexed { i, code -> ram[screen + row * 40 + i] = code.toByte() }
    }

    /** [text]'s letters as the upper-case set's screen codes. */
    private fun codes(text: String) = text.map { if (it in 'A'..'Z') it - 'A' + 1 else it.code }

    private fun read() = C64TextScreen.read(memory, ScreenArea.WHOLE)

    @Test
    fun basicsScreenIsReadAtItsPlace() {
        put(0x0400, 1, codes("READY."))
        put(0x0400, 24, codes("LIST 10"))
        val grid = read()!!
        assertEquals(listOf("ready", "list"), grid.words())
        assertEquals("ready", grid.wordAt(1.5f / 40, 1.5f / 25))
    }

    @Test
    fun theScreenIsWhereTheBankAndPointersSay() {
        bank(2)
        vic(control = 0x1B, control2 = 0xC8, pointers = 0x25)
        put(0x8800, 0, codes("MOVED"))
        put(0x0400, 0, codes("STALE"))
        assertEquals(listOf("moved"), read()!!.words())
    }

    @Test
    fun theLowerCaseSetHasSmallLettersThenCapitals() {
        vic(control = 0x1B, control2 = 0xC8, pointers = 0x17)
        put(0x0400, 0, listOf(8, 9, 32, 66, 25, 5))
        assertEquals(listOf("hi", "bye"), read()!!.words())
        assertEquals('h', C64TextScreen.char(8, lowerCase = true))
        assertEquals('B', C64TextScreen.char(66, lowerCase = true))
    }

    @Test
    fun aReversedLetterIsTheLetterAndAGraphicIsASpace() {
        assertEquals('A', C64TextScreen.char(0x81, lowerCase = false))
        assertEquals('£', C64TextScreen.char(28, lowerCase = false))
        assertEquals(' ', C64TextScreen.char(66, lowerCase = false))
        assertEquals('A', C64TextScreen.char(0x41, lowerCase = false, extendedColour = true))
    }

    @Test
    fun extendedColourTextIsReadByItsLowSixBits() {
        vic(control = 0x5B, control2 = 0xC8, pointers = 0x15)
        put(0x0400, 0, codes("RUN").map { it or 0xC0 })
        assertEquals(listOf("run"), read()!!.words())
    }

    @Test
    fun noTextOnABitmapABlankedScreenOrAGamesOwnFont() {
        vic(control = 0x3B, control2 = 0xC8, pointers = 0x15)
        assertNull("bitmap", read())
        vic(control = 0x0B, control2 = 0xC8, pointers = 0x15)
        assertNull("blanked", read())
        vic(control = 0x5B, control2 = 0xD8, pointers = 0x15)
        assertNull("extended colour and multicolour: a black screen", read())
        vic(control = 0x1B, control2 = 0xC8, pointers = 0x1C)
        assertNull("characters in RAM", read())
        vic(control = 0x1B, control2 = 0xC8, pointers = 0x15)
        bank(1)
        assertNull("no character ROM in bank 1", read())
    }

    @Test
    fun noTextWithoutTheChipsRegisters() {
        assertNull(C64TextScreen.read({ space, address, size -> if (space == "") ram.copyOfRange(address.toInt(), address.toInt() + size) else null }, ScreenArea.WHOLE))
    }
}
