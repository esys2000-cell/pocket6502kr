package com.rainbowdev.pocket.input

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

/** The joystick maths shared by the touch joystick and (later) controller sticks. */
class JoystickResponseTest {
    private fun apply(x: Float, y: Float, dead: Float = 0f, sens: Float = 1f, curve: Float = 1f) =
        JoystickResponse.apply(x, y, deadZone = dead, sensitivity = sens, responseCurve = curve)

    private fun length(p: Pair<Float, Float>) = sqrt(p.first * p.first + p.second * p.second)

    @Test
    fun insideTheDeadZoneIsCentred() {
        assertEquals(0f to 0f, apply(0.1f, 0.1f, dead = 0.2f))
    }

    @Test
    fun deadZoneOfOneAlwaysCentres() {
        assertEquals(0f to 0f, apply(1f, 0f, dead = 1f))
    }

    @Test
    fun fullPushReachesTheEdge() {
        assertEquals(1f, length(apply(1f, 0f, dead = 0.2f)), 0.0001f)
        assertEquals(1f, length(apply(0f, -1f, dead = 0.2f)), 0.0001f)
    }

    @Test
    fun directionNeverChanges() {
        val (x, y) = apply(0.6f, -0.8f, dead = 0.1f, sens = 1.5f, curve = 2f)
        assertEquals(0.6f / 0.8f, x / -y, 0.0001f)
        assertEquals(true, x > 0f && y < 0f)
    }

    @Test
    fun deadZoneIsTakenOffBeforeScaling() {
        // Pushed 60% with a 20% dead zone: half way through the usable range.
        assertEquals(0.5f, apply(0.6f, 0f, dead = 0.2f).first, 0.0001f)
    }

    @Test
    fun sensitivityScalesUpButNeverPastTheEdge() {
        assertEquals(0.75f, apply(0.5f, 0f, sens = 1.5f).first, 0.0001f)
        assertEquals(1f, apply(0.9f, 0f, sens = 1.5f).first, 0.0001f)
    }

    @Test
    fun curveAboveOneIsMorePreciseNearTheCentre() {
        assertEquals(0.25f, apply(0.5f, 0f, curve = 2f).first, 0.0001f)
        // Below one is snappier.
        assertEquals(sqrt(0.5f), apply(0.5f, 0f, curve = 0.5f).first, 0.0001f)
    }
}
