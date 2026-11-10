package com.rainbowdev.pocket.controls

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomInputResizeTest {
    private val unchanged = Offset(1f, 1f)

    @Test
    fun spreadingAcrossStretchesOnlyTheWidth() {
        val stretch = pinchStretch(
            before = listOf(Offset(100f, 200f), Offset(200f, 204f)),
            after = listOf(Offset(90f, 200f), Offset(210f, 204f)),
            minSpreadPx = 10f
        )

        assertEquals(Offset(1.2f, 1f), stretch)
    }

    @Test
    fun spreadingDiagonallyStretchesBothWays() {
        val stretch = pinchStretch(
            before = listOf(Offset(100f, 100f), Offset(200f, 200f)),
            after = listOf(Offset(50f, 50f), Offset(250f, 250f)),
            minSpreadPx = 10f
        )

        assertEquals(Offset(2f, 2f), stretch)
    }

    @Test
    fun oneFingerDoesntStretch() {
        assertEquals(unchanged, pinchStretch(listOf(Offset(0f, 0f)), listOf(Offset(9f, 9f)), 10f))
    }

    @Test
    fun aTouchpadGrowsTallAboutItsCentreUpToTheStrip() {
        var bounds = LogicalBounds(0f, 8f, 12f, 16f)
        repeat(10) { bounds = bounds.pinched(CustomControlType.TOUCHPAD, 1f, Offset(1f, 1.2f), 12f, 32f) }

        assertEquals(LogicalBounds(0f, 0f, 12f, 32f), bounds)
    }

    @Test
    fun aKeyChangesShapeWithinItsSizes() {
        val bounds = LogicalBounds(4f, 4f, 4f, 4f).pinched(CustomControlType.KEY, 1f, Offset(1.2f, 0.8f), 12f, 32f)

        assertEquals(4.8f, bounds.width, 0.001f)
        assertEquals(3.2f, bounds.height, 0.001f)
    }

    @Test
    fun aRoundControlGrowsEvenlyByTheZoom() {
        val bounds = LogicalBounds(0f, 0f, 5f, 5f).pinched(CustomControlType.PADDLE_BUTTON, 1.2f, Offset(1.2f, 1f), 12f, 32f)

        assertEquals(6f, bounds.width, 0.001f)
        assertEquals(6f, bounds.height, 0.001f)
    }

    @Test
    fun aFireButtonStopsAtTheSizeTheValidatorAllows() {
        var bounds = LogicalBounds(0f, 0f, 7f, 7f)
        repeat(5) { bounds = bounds.pinched(CustomControlType.PADDLE_BUTTON, 1.2f, unchanged, 12f, 32f) }

        assertEquals(CustomControlType.PADDLE_BUTTON.widths.endInclusive, bounds.width)
    }
}
