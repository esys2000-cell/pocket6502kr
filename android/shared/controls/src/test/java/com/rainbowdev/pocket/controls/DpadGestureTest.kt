package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.controls.DpadGesture.Event.Press
import com.rainbowdev.pocket.controls.DpadGesture.Event.Release
import com.rainbowdev.pocket.controls.DpadGesture.Event.Tap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Every rule of the D-pad's centre key, for all four combinations of
 * "press on lift" and "press when sliding in".
 */
class DpadGestureTest {
    private val n = DpadSector.NORTH
    private val e = DpadSector.EAST
    private val w = DpadSector.WEST
    private val mid = DpadSector.CENTRE

    // Aim pad: directions plus FIRE (L) in the middle.
    private val aim = mapOf(n to "O", e to ";", w to "K", mid to "L")

    private fun pad(lift: Boolean, slide: Boolean, keys: Map<DpadSector, String?> = aim) =
        DpadGesture(keys, centreOnLift = lift, centreOnSlide = slide)

    private val allCombinations = listOf(true to true, true to false, false to true, false to false)

    // --- Rules that are the same for every combination ------------------

    @Test
    fun touchingTheMiddleAlwaysPressesTheCentre() {
        allCombinations.forEach { (lift, slide) ->
            val gesture = pad(lift, slide)
            assertEquals("lift=$lift slide=$slide", listOf(Press(mid, "L")), gesture.down(mid))
            assertEquals(mid, gesture.lit)
        }
    }

    @Test
    fun liftingOffThePressedMiddleNeverTapsItAgain() {
        allCombinations.forEach { (lift, slide) ->
            val gesture = pad(lift, slide)
            gesture.down(mid)
            assertEquals("lift=$lift slide=$slide", listOf(Release), gesture.up())
        }
    }

    @Test
    fun touchingADirectionPressesIt() {
        allCombinations.forEach { (lift, slide) ->
            assertEquals(listOf(Press(n, "O")), pad(lift, slide).down(n))
        }
    }

    @Test
    fun slidingBetweenDirectionsSwapsTheKey() {
        allCombinations.forEach { (lift, slide) ->
            val gesture = pad(lift, slide)
            gesture.down(n)
            assertEquals(listOf(Release, Press(e, ";")), gesture.move(e))
            assertEquals(e, gesture.held)
        }
    }

    @Test
    fun slidingOutOfTheMiddleReleasesTheCentre() {
        allCombinations.forEach { (lift, slide) ->
            val gesture = pad(lift, slide)
            gesture.down(mid)
            assertEquals(listOf(Release, Press(n, "O")), gesture.move(n))
        }
    }

    @Test
    fun aCancelledTouchReleasesButNeverTaps() {
        allCombinations.forEach { (lift, slide) ->
            val gesture = pad(lift, slide)
            gesture.down(n)
            assertEquals(listOf(Release), gesture.cancel())
            assertNull(gesture.held)
        }
    }

    @Test
    fun movingWithinTheSameSliceDoesNothing() {
        val gesture = pad(lift = true, slide = true)
        gesture.down(n)
        assertEquals(emptyList<DpadGesture.Event>(), gesture.move(n))
    }

    // --- Press on lift ---------------------------------------------------

    @Test
    fun liftOnTapsTheCentreAfterADirection() {
        val gesture = pad(lift = true, slide = true)
        gesture.down(n)
        assertEquals(listOf(Release, Tap("L")), gesture.up())
    }

    @Test
    fun liftOffJustReleasesTheDirection() {
        val gesture = pad(lift = false, slide = true)
        gesture.down(n)
        assertEquals(listOf(Release), gesture.up())
    }

    @Test
    fun noCentreKeyMeansNoTapOnLift() {
        val gesture = pad(lift = true, slide = true, keys = mapOf(n to "W"))
        gesture.down(n)
        assertEquals(listOf(Release), gesture.up())
    }

    // --- Press when sliding in -------------------------------------------

    @Test
    fun slideOnPressesTheCentreWhenSlidingIn() {
        val gesture = pad(lift = true, slide = true)
        gesture.down(n)
        assertEquals(listOf(Release, Press(mid, "L")), gesture.move(mid))
        assertEquals(mid, gesture.lit)
    }

    @Test
    fun slideOffGoesNeutralInTheMiddle() {
        val gesture = pad(lift = true, slide = false)
        gesture.down(n)
        assertEquals(listOf(Release), gesture.move(mid))
        assertNull(gesture.held)
        // Nothing is pressed, so the middle isn't lit.
        assertNull(gesture.lit)
        assertEquals(mid, gesture.position)
    }

    @Test
    fun slideOffThenOutPressesTheNewDirection() {
        val gesture = pad(lift = false, slide = false)
        gesture.down(n)
        gesture.move(mid)
        assertEquals(listOf(Press(e, ";")), gesture.move(e))
    }

    // --- Both settings together ------------------------------------------

    @Test
    fun liftOnSlideOffTapsAfterGoingNeutralInTheMiddle() {
        // Slid in without pressing, then let go: letting go still means "stop".
        val gesture = pad(lift = true, slide = false)
        gesture.down(n)
        gesture.move(mid)
        assertEquals(listOf(Tap("L")), gesture.up())
    }

    @Test
    fun liftOnSlideOnDoesNotTapTwiceAfterSlidingIn() {
        val gesture = pad(lift = true, slide = true)
        gesture.down(n)
        gesture.move(mid)
        assertEquals(listOf(Release), gesture.up())
    }

    @Test
    fun bothOffFiresOnlyWhenTheMiddleIsTapped() {
        // Beyond Castle Wolfenstein: aim around freely, never fire by accident.
        val gesture = pad(lift = false, slide = false)
        val events = gesture.down(w) + gesture.move(mid) + gesture.move(e) +
            gesture.move(n) + gesture.up()
        assertEquals(false, events.any { it == Tap("L") || it == Press(mid, "L") })

        val tap = pad(lift = false, slide = false)
        assertEquals(listOf(Press(mid, "L")), tap.down(mid))
        assertEquals(listOf(Release), tap.up())
    }

    @Test
    fun defaultsBehaveAsBefore() {
        // Today's D-pad: lift and slide both press the centre.
        val gesture = DpadGesture(aim)
        gesture.down(n)
        assertEquals(listOf(Release, Press(mid, "L")), gesture.move(mid))
        assertEquals(listOf(Release, Press(e, ";")), gesture.move(e))
        assertEquals(listOf(Release, Tap("L")), gesture.up())
    }

    @Test
    fun twoPadsDoNotAffectEachOther() {
        // One pad per strip, each with its own settings and its own finger.
        val move = DpadGesture(mapOf(n to "W", mid to "S"))
        val aimPad = pad(lift = false, slide = false)

        move.down(n)
        aimPad.down(e)
        assertEquals(listOf(Release), aimPad.up())
        assertEquals(n, move.held)
        assertEquals(listOf(Release, Tap("S")), move.up())
    }

    @Test
    fun unassignedSlicesPressNothingButStillCount() {
        val gesture = pad(lift = true, slide = true, keys = mapOf(mid to "S"))
        assertEquals(emptyList<DpadGesture.Event>(), gesture.down(n))
        assertNull(gesture.held)
        assertEquals(listOf(Tap("S")), gesture.up())
    }
}
