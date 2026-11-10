package com.rainbowdev.pocket.libretro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** A family's typing table is checked when it's made. */
class TypingTableTest {
    private val shiftedOne = TypingStroke(key = 49, modifier = 304)

    @Test
    fun bytesNotGivenTypeNothing() {
        val table = TypingTable.of(mapOf('!'.code to shiftedOne))
        assertEquals(TypingTable.SIZE, table.strokes.size)
        assertEquals(shiftedOne, table.strokes['!'.code])
        assertEquals(TypingStroke.NONE, table.strokes['a'.code])
    }

    @Test
    fun aTableOfTheWrongSizeIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { TypingTable(List(10) { TypingStroke.NONE }) }
    }

    @Test
    fun keysMustBeRetrokCodes() {
        assertThrows(IllegalArgumentException::class.java) { TypingTable.of(mapOf(1 to TypingStroke(324))) }
        assertThrows(IllegalArgumentException::class.java) { TypingTable.of(mapOf(1 to TypingStroke(97, modifier = -1))) }
    }

    @Test
    fun aModifierNeedsAKey() {
        assertThrows(IllegalArgumentException::class.java) { TypingTable.of(mapOf(1 to TypingStroke(0, modifier = 304))) }
    }

    @Test
    fun bytesAreZeroTo255() {
        assertThrows(IllegalArgumentException::class.java) { TypingTable.of(mapOf(256 to shiftedOne)) }
    }
}
