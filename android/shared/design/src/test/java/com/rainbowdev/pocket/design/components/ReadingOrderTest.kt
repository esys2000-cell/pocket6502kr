package com.rainbowdev.pocket.design.components

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingOrderTest {
    private fun box(left: Float, top: Float, width: Float = 40f, height: Float = 20f) = Rect(left, top, left + width, top + height)

    @Test
    fun oneLineReadsLeftToRightWhateverOrderItWasDrawnIn() {
        val boxes = listOf(box(100f, 0f), box(0f, 0f), box(50f, 0f))
        assertEquals(listOf(1, 2, 0), readingOrder(boxes))
    }

    @Test
    fun buttonsOfDifferentHeightsCentredOnALineStayOneLine() {
        // A tall ▶ BOOT beside shorter buttons: its top is higher, but it's the same line.
        val boxes = listOf(box(0f, 4f, height = 20f), box(50f, 0f, height = 36f), box(100f, 6f, height = 16f))
        assertEquals("left to right, not by top", listOf(0, 1, 2), readingOrder(boxes))
    }

    @Test
    fun aWrappedRowReadsLineByLine() {
        val boxes = listOf(box(0f, 0f), box(50f, 0f), box(100f, 0f), box(0f, 30f), box(50f, 30f))
        assertEquals(listOf(0, 1, 2, 3, 4), readingOrder(boxes))
        assertEquals("the second line after the first, though its first box is further left than the line's last",
            listOf(1, 0, 2), readingOrder(listOf(box(50f, 0f), box(0f, 0f), box(0f, 30f))))
    }

    @Test
    fun noBoxesNoOrder() {
        assertEquals(emptyList<Int>(), readingOrder(emptyList()))
    }
}
