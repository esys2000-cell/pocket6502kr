package com.rainbowdev.pocket.controls

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

/** The editor drops keys with the same slice check the game uses. */
class DpadSectorTest {

    private fun at(x: Float, y: Float) = dpadSector(Offset(x, y), 90, 90, previous = null)

    @Test
    fun centreIsTheSmallMiddleCircle() {
        assertEquals(DpadSector.CENTRE, at(45f, 45f))
        assertEquals(DpadSector.CENTRE, at(50f, 45f))
    }

    @Test
    fun straightDirections() {
        assertEquals(DpadSector.NORTH, at(45f, 5f))
        assertEquals(DpadSector.SOUTH, at(45f, 85f))
        assertEquals(DpadSector.WEST, at(5f, 45f))
        assertEquals(DpadSector.EAST, at(85f, 45f))
    }

    @Test
    fun diagonalsAreSlicesNotCornerSquares() {
        assertEquals(DpadSector.NORTH_EAST, at(80f, 10f))
        // In the old 3x3 grid this was the north-east corner square; in the
        // game it's north, and the editor now agrees.
        assertEquals(DpadSector.NORTH, at(61f, 2f))
    }
}
