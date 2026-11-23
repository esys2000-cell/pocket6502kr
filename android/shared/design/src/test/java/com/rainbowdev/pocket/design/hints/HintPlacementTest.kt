package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a hint's bubble goes beside its target. */
class HintPlacementTest {
    private val screenW = 1000f
    private val screenH = 500f

    private fun place(target: HintRect, w: Float = 200f, h: Float = 100f) =
        HintPlacements.place(target, w, h, screenW, screenH, gap = 10f, margin = 8f)

    @Test
    fun aTargetTooBigToSitBesideGetsTheBubbleInsideItsTopWithNoArrow() {
        // The picture, nearly the whole screen: no room on any side.
        val p = place(HintRect(100f, 40f, 900f, 480f))
        assertTrue(p.arrows.isEmpty())
        assertEquals(40f + 10f, p.y)
        assertEquals(500f - 100f, p.x)
    }

    @Test
    fun overASmallPictureTheBubbleSitsJustAboveTheHand() {
        // Too narrow beside it (strips) and too short above / below, but
        // room above the hand at its middle.
        val target = HintRect(150f, 60f, 850f, 460f)
        val hand = HintRect(480f, 250f, 540f, 310f)
        val p = HintPlacements.place(target, 200f, 100f, screenW, screenH, gap = 10f, margin = 8f, keepClear = hand)
        assertTrue(p.arrows.isEmpty())
        assertEquals(250f - 10f - 100f, p.y)
        assertTrue(p.y + 100f <= hand.top)
    }

    @Test
    fun withNoRoomAboveTheHandTheBubbleGoesBelowIt() {
        val target = HintRect(150f, 20f, 850f, 440f)
        val hand = HintRect(480f, 100f, 540f, 160f)
        val p = HintPlacements.place(target, 200f, 100f, screenW, screenH, gap = 10f, margin = 8f, keepClear = hand)
        assertEquals(160f + 10f, p.y)
        assertTrue(p.y >= hand.bottom)
    }

    @Test
    fun aToolbarTargetGetsTheBubbleAbove() {
        val p = place(HintRect(500f, 450f, 540f, 490f))
        val arrow = p.arrows.single()
        assertEquals(HintSide.ABOVE, arrow.side)
        assertEquals(450f - 10f - 100f, p.y)
        assertEquals(520f, arrow.baseX)
        assertEquals(450f, arrow.tipY)
    }

    @Test
    fun theLeftStripGetsTheBubbleToItsRight() {
        val p = place(HintRect(0f, 0f, 180f, 450f))
        val arrow = p.arrows.single()
        assertEquals(HintSide.RIGHT, arrow.side)
        assertEquals(190f, p.x)
        assertEquals(p.x, arrow.baseX)
        assertEquals(180f, arrow.tipX)
    }

    @Test
    fun aTargetOnTheRightGetsTheBubbleToItsLeft() {
        val p = place(HintRect(950f, 100f, 990f, 300f))
        assertEquals(HintSide.LEFT, p.arrows.single().side)
        assertEquals(950f - 10f - 200f, p.x)
    }

    @Test
    fun aGridFillingTheRightGetsTheBubbleOnItsLeftNotOverItsCards() {
        // The library's grid: everything right of DRIVES, under the top bar.
        val grid = HintRect(300f, 40f, 1000f, 500f)
        val p = place(grid)
        assertEquals(HintSide.LEFT, p.arrows.single().side)
        assertTrue("clear of the cards", p.x + 200f <= grid.left)
    }

    @Test
    fun aBubbleNarrowsToFitBesideItsTarget() {
        // DRIVES leaves 270 beside the grid: room for a 252-wide bubble, not a 260 one.
        val grid = HintRect(270f, 40f, 1000f, 500f)
        val w = HintPlacements.widthBeside(grid, maxWidth = 260f, minWidth = 200f, screenWidth = screenW, screenHeight = screenH, gap = 10f, margin = 8f)
        assertEquals(252f, w)
        assertEquals("then it fits on the left", HintSide.LEFT, place(grid, w = w).arrows.single().side)
    }

    @Test
    fun aBubbleKeepsItsWidthWithRoomOrWithTooLittle() {
        fun width(target: HintRect) = HintPlacements.widthBeside(target, 260f, 200f, screenW, screenH, gap = 10f, margin = 8f)
        assertEquals("room to spare", 260f, width(HintRect(400f, 40f, 500f, 100f)))
        assertEquals("under the narrowest: it goes over the target as before", 260f, width(HintRect(150f, 40f, 850f, 460f)))
        assertEquals("low on the screen: it goes above", 260f, width(HintRect(220f, 420f, 1000f, 480f)))
    }

    @Test
    fun theBubbleStaysOnScreen() {
        val p = place(HintRect(970f, 460f, 1000f, 500f))
        assertTrue(p.x + 200f <= screenW - 8f)
        assertTrue(p.arrows.single().baseX in p.x..p.x + 200f)
    }

    @Test
    fun betweenTwoStripsTheBubbleIsCentredWithAnArrowToEach() {
        val left = HintRect(0f, 0f, 180f, 450f)
        val right = HintRect(820f, 0f, 1000f, 450f)
        val p = HintPlacements.placeBetween(left, right, 200f, 100f, screenW, screenH, margin = 8f)
        assertEquals(400f, p.x)
        assertEquals(175f, p.y)
        val (toLeft, toRight) = p.arrows
        assertEquals(400f, toLeft.baseX)
        assertEquals(180f, toLeft.tipX)
        assertEquals(600f, toRight.baseX)
        assertEquals(820f, toRight.tipX)
    }

    @Test
    fun aPointIsOnARectWithinItsEdges() {
        val bubble = HintRect(10f, 20f, 110f, 70f)
        assertTrue("its middle", bubble.contains(60f, 45f))
        assertTrue("an edge counts", bubble.contains(10f, 70f))
        assertFalse("just left of it", bubble.contains(9.9f, 45f))
        assertFalse("below it", bubble.contains(60f, 70.1f))
    }
}
