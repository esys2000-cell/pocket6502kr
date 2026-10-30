package com.pocket6502.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a hint's bubble goes beside its target. */
class HintPlacementTest {
    private val screenW = 1000f
    private val screenH = 500f

    private fun place(target: HintRect, w: Float = 200f, h: Float = 100f) =
        HintPlacements.place(target, w, h, screenW, screenH, gap = 10f, margin = 8f)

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
}
