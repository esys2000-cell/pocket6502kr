package com.rainbowdev.pocket.libretro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** A family's typing table is checked when it's made. */
class TypingTableTest {
    private val shiftedOne = KeyStroke(key = 49, modifier = 304)

    @Test
    fun bytesNotGivenTypeNothing() {
        val table = TypingTable.of(mapOf('!'.code to shiftedOne))
        assertEquals(TypingTable.SIZE, table.strokes.size)
        assertEquals(shiftedOne, table.strokes['!'.code])
        assertEquals(KeyStroke.NONE, table.strokes['a'.code])
    }

    @Test
    fun aTableOfTheWrongSizeIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { TypingTable(List(10) { KeyStroke.NONE }) }
    }

    @Test
    fun bytesAreZeroTo255() {
        assertThrows(IllegalArgumentException::class.java) { TypingTable.of(mapOf(256 to shiftedOne)) }
    }
}
