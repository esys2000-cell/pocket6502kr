package com.rainbowdev.pocket.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridMovesTest {
    /** 4 a row, 10 tiles: rows 0–3, 4–7, and 8–9. */
    private val grid = GridMoves(columns = 4, count = 10)

    @Test
    fun upAndDownKeepTheColumn() {
        assertEquals("2nd column, up a row: still the 2nd", 1, grid.from(5, GridStep.UP))
        assertEquals("2nd column, down a row: still the 2nd", 5, grid.from(1, GridStep.DOWN))
        assertEquals(9, grid.from(5, GridStep.DOWN))
    }

    @Test
    fun downToAShortLastRowGoesToItsLastTile() {
        assertEquals("4th column over a row of two: its last tile", 9, grid.from(7, GridStep.DOWN))
    }

    @Test
    fun offTheTopOrBottomRowTheTabOrderTakesOver() {
        assertNull("above the top row", grid.from(2, GridStep.UP))
        assertNull("below the last row", grid.from(9, GridStep.DOWN))
        assertNull("below a tile with no row under it", grid.from(8, GridStep.DOWN))
    }

    @Test
    fun aTileNotInTheGridGoesNowhere() {
        assertNull(grid.from(10, GridStep.UP))
        assertNull(GridMoves(columns = 4, count = 0).from(0, GridStep.DOWN))
    }
}
