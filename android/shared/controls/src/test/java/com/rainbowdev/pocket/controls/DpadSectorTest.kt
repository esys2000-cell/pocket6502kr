package com.rainbowdev.pocket.controls

import androidx.compose.ui.geometry.Offset
import com.rainbowdev.pocket.core.JoystickState
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** The editor drops keys with the same slice check the game uses: a digital joystick's eight ways. */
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

    /** A finger [degrees] clockwise from right (y down), near the rim of a 90-wide D-pad. */
    private fun towards(degrees: Double, previous: DpadSector? = null) = Math.toRadians(degrees).let {
        dpadSector(Offset(45f + 40f * cos(it).toFloat(), 45f + 40f * sin(it).toFloat()), 90, 90, previous)
    }

    @Test
    fun aThumbDriftingOffStraightStillPressesStraight() {
        assertEquals("right takes 60°, as a joystick's switches do", DpadSector.EAST, towards(-25.0))
        assertEquals(DpadSector.NORTH_EAST, towards(-35.0))
    }

    @Test
    fun aHeldDirectionStaysUntilClearlyLeft() {
        assertEquals("8° past its slice", DpadSector.EAST, towards(-37.0, previous = DpadSector.EAST))
        assertEquals(DpadSector.NORTH_EAST, towards(-40.0, previous = DpadSector.EAST))
    }

    @Test
    fun everyDirectionIsTheJoysticksOwn() {
        DpadSector.entries.filter { it != DpadSector.CENTRE }.forEach { sector ->
            val middle = requireNotNull(JoystickState.degreesOf(sector.directions))
            assertEquals("pushed straight at it, the D-pad presses it", sector, towards(middle))
        }
    }
}
