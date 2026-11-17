package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.FrameScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureTouchpadTest {
    private data class Ev(val dx: Int, val dy: Int, val down: Boolean)

    /** Timers run by hand: [advance] fires what's due. */
    private class FakeTimers : TouchpadTimers {
        var now = 0L
        private val pending = mutableListOf<Pair<Long, () -> Unit>>()
        override fun schedule(delayMs: Long, block: () -> Unit): () -> Unit {
            val entry = (now + delayMs) to block
            pending += entry
            return { pending.remove(entry) }
        }
        fun advance(ms: Long) {
            now += ms
            pending.filter { it.first <= now }.forEach { pending.remove(it); it.second() }
        }
    }

    private val events = mutableListOf<Ev>()
    private var syncs = 0
    private var buzzes = 0
    private val timers = FakeTimers()
    private val pad = PictureTouchpad(
        mouse = { dx, dy, down -> events += Ev(dx, dy, down) },
        sync = { syncs++ },
        buzz = { buzzes++ },
        timers = timers,
        touchSlopPx = 10f,
        density = 1f
    )

    private fun at(ms: Long) { timers.advance(ms - timers.now) }

    @Test
    fun tapClicksAndReleasesAfterTheTapTime() {
        pad.down(100f, 100f, 0); at(50)
        pad.up(50)
        assertEquals(listOf(Ev(0, 0, true)), events)
        at(50 + PictureTouchpad.TAP_MS)
        assertEquals(listOf(Ev(0, 0, true), Ev(0, 0, false)), events)
        assertEquals(1, syncs)
    }

    @Test
    fun tapTwiceIsADoubleClick() {
        pad.down(100f, 100f, 0); pad.up(50)
        at(150)
        pad.down(100f, 100f, 150); pad.up(200)
        assertEquals(
            listOf(Ev(0, 0, true), Ev(0, 0, false), Ev(0, 0, true), Ev(0, 0, false)),
            events
        )
        at(2000)
        assertEquals(4, events.size)    // the first tap's release was cancelled
    }

    @Test
    fun slowDragMovesOneToOneWithoutTheButton() {
        pad.down(100f, 100f, 0)
        pad.move(120f, 100f, 10)        // past the slop: starts the drag here
        pad.move(130f, 105f, 1000)      // slow: gain 1
        pad.up(1100)
        assertEquals(listOf(Ev(10, 5, false)), events)
        at(5000)
        assertEquals(1, events.size)    // not a tap: no click
    }

    @Test
    fun frameScaleTurnsScreenPixelsIntoFramePixelsAcrossAndDown() {
        pad.frameScale = FrameScale(x = 0.5f, y = 0.25f)
        pad.down(0f, 0f, 0)
        pad.move(20f, 40f, 10)
        pad.move(40f, 80f, 2000)
        assertEquals(listOf(Ev(10, 10, false)), events)
    }

    @Test
    fun fastSwipesGoFurtherUpToThreeTimes() {
        pad.down(0f, 0f, 0)
        pad.move(20f, 0f, 10)
        pad.move(120f, 0f, 20)          // 10 px/ms: capped at 3×
        assertEquals(listOf(Ev(300, 0, false)), events)
    }

    @Test
    fun sensitivityScalesEveryMove() {
        pad.feel = TouchpadFeel(sensitivity = 2f)
        pad.down(0f, 0f, 0)
        pad.move(20f, 0f, 10)
        pad.move(30f, 0f, 1000)         // slow: no acceleration
        assertEquals(listOf(Ev(20, 0, false)), events)
    }

    @Test
    fun accelerationIsTheMostAFastSwipeIsMultipliedBy() {
        pad.feel = TouchpadFeel(acceleration = 1f)
        pad.down(0f, 0f, 0)
        pad.move(20f, 0f, 10)
        pad.move(120f, 0f, 20)          // 10 px/ms, but acceleration is off
        assertEquals(listOf(Ev(100, 0, false)), events)
    }

    @Test
    fun tapThenDragHoldsTheButton() {
        pad.down(0f, 0f, 0); pad.up(50)
        at(100)
        pad.down(0f, 0f, 100)
        pad.move(20f, 0f, 110)
        pad.move(30f, 0f, 1000)
        pad.up(1100)
        assertEquals(listOf(Ev(0, 0, true), Ev(10, 0, true), Ev(0, 0, false)), events)
    }

    @Test
    fun touchAndHoldStillPressesAndBuzzes() {
        pad.down(0f, 0f, 0)
        at(PictureTouchpad.LONG_PRESS_MS)
        assertEquals(listOf(Ev(0, 0, true)), events)
        assertEquals(1, buzzes)
        pad.move(20f, 0f, 500)
        pad.move(30f, 0f, 1500)
        pad.up(1600)
        assertEquals(listOf(Ev(0, 0, true), Ev(10, 0, true), Ev(0, 0, false)), events)
    }

    @Test
    fun movingBeforeTheHoldTimeIsntAPress() {
        pad.down(0f, 0f, 0)
        pad.move(20f, 0f, 100)
        at(1000)
        assertTrue(events.none { it.down })
        assertEquals(0, buzzes)
    }

    @Test
    fun cancelLetsGoOfAHeldButton() {
        pad.down(0f, 0f, 0)
        at(PictureTouchpad.LONG_PRESS_MS)
        pad.cancel()
        assertEquals(listOf(Ev(0, 0, true), Ev(0, 0, false)), events)
    }

    @Test
    fun noSyncWhileTheButtonIsHeldFromATap() {
        pad.down(0f, 0f, 0); pad.up(50)
        pad.down(0f, 0f, 100)
        assertEquals(1, syncs)
    }
}
