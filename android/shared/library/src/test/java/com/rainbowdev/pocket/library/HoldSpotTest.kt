package com.rainbowdev.pocket.library

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where HOLD TO SELECT points: the first card or row you can hold, with the grid or list at the top. */
class HoldSpotTest {
    private val card = IntSize(200, 260)

    @Test
    fun withNothingBeforeItTheSpotIsTheTopLeftCard() {
        assertEquals(HoldSpot(IntOffset(0, 0), card), HoldSpot.at(0, columns = 4, item = card, gap = 16))
    }

    @Test
    fun afterTheBackCardTheSpotIsTheNextCardAlong() {
        assertEquals("one card and one gap along, same row", HoldSpot(IntOffset(216, 0), card), HoldSpot.at(1, columns = 4, item = card, gap = 16))
    }

    @Test
    fun inAListTheSpotAfterTheBackRowIsTheRowBelow() {
        val row = IntSize(900, 70)
        assertEquals("one row and one gap down", HoldSpot(IntOffset(0, 74), row), HoldSpot.at(1, columns = 1, item = row, gap = 4))
    }
}
