package com.pocket6502.custominput

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CustomInputMoveTest {

    @Test
    fun movesGroupedControlsByOffset() {
        val profile = CustomInputProfile(
            controls = listOf(
                control("a", 0f, 0f, 4f, 4f),
                control("b", 4f, 0f, 4f, 4f)
            )
        )
        val anchors = mapOf(
            "a" to LogicalBounds(0f, 0f, 4f, 4f),
            "b" to LogicalBounds(4f, 0f, 4f, 4f)
        )
        val result = applyMoveOffset(profile, anchors, 2f, 3f)
        assertNotNull(result)
        val a = result!!.controls.first { it.id == "a" }
        val b = result.controls.first { it.id == "b" }
        assertEquals(2f, a.bounds.x)
        assertEquals(3f, a.bounds.y)
        assertEquals(6f, b.bounds.x)
        assertEquals(3f, b.bounds.y)
    }

    @Test
    fun clampsToStripBounds() {
        val profile = CustomInputProfile(
            widthUnits = 12f,
            heightUnits = 32f,
            controls = listOf(
                control("a", 8f, 0f, 4f, 4f)
            )
        )
        val anchors = mapOf("a" to LogicalBounds(8f, 0f, 4f, 4f))
        // Trying to move +5 but max is 0 (already at right edge: 8+4=12)
        val result = applyMoveOffset(profile, anchors, 5f, 0f)
        assertNotNull(result)
        val a = result!!.controls.first { it.id == "a" }
        assertEquals(8f, a.bounds.x) // clamped, no movement
    }

    @Test
    fun emptyAnchorsReturnsNull() {
        val profile = CustomInputProfile(
            controls = listOf(control("a", 0f, 0f, 4f, 4f))
        )
        assertNull(applyMoveOffset(profile, emptyMap(), 1f, 1f))
    }

    @Test
    fun ungroupedControlsUnchanged() {
        val profile = CustomInputProfile(
            controls = listOf(
                control("a", 0f, 0f, 4f, 4f),
                control("b", 4f, 4f, 4f, 4f)
            )
        )
        val anchors = mapOf("a" to LogicalBounds(0f, 0f, 4f, 4f))
        val result = applyMoveOffset(profile, anchors, 2f, 2f)!!
        val b = result.controls.first { it.id == "b" }
        assertEquals(4f, b.bounds.x)
        assertEquals(4f, b.bounds.y)
    }

    @Test
    fun snapsToGrid() {
        val profile = CustomInputProfile(
            snapUnits = 0.5f,
            controls = listOf(control("a", 0f, 0f, 4f, 4f))
        )
        val anchors = mapOf("a" to LogicalBounds(0f, 0f, 4f, 4f))
        val result = applyMoveOffset(profile, anchors, 1.3f, 0.7f)!!
        val a = result.controls.first { it.id == "a" }
        assertEquals(1.5f, a.bounds.x) // 1.3 snapped to 1.5
        assertEquals(0.5f, a.bounds.y) // 0.7 snapped to 0.5
    }

    private fun control(id: String, x: Float, y: Float, w: Float, h: Float) = CustomControl(
        id = id,
        type = CustomControlType.KEY,
        side = CustomSide.LEFT,
        bounds = LogicalBounds(x, y, w, h),
        text = id.uppercase(),
        action = id.uppercase()
    )
}
