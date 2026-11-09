package com.rainbowdev.pocket.controls

import com.pocket6502.input.AppleKeyboardFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomInputArrangeTest {
    @Test
    fun keysFlowThreePerRowAtFourByFour() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("k-z", CustomSide.LEFT, "Z"),
                key("k-a", CustomSide.LEFT, "A"),
                key("k-m", CustomSide.LEFT, "M"),
                key("k-b", CustomSide.LEFT, "B")
            )
        )

        val result = arrangeSide(profile, CustomSide.LEFT, AppleKeyboardFamily.APPLE_IIE)
        assertTrue(result is ArrangeResult.Applied)
        val arranged = (result as ArrangeResult.Applied).profile.controls
            .filter { it.side == CustomSide.LEFT }
            .sortedBy { it.bounds.y * 100 + it.bounds.x }

        // Alphabetical: A B M Z
        assertEquals(
            listOf("A", "B", "M", "Z").map { ControlSettings.Key(it, text = it) },
            arranged.map { it.settings }
        )
        arranged.forEach {
            assertEquals(4f, it.bounds.width)
            assertEquals(4f, it.bounds.height)
        }
        assertEquals(0f, arranged[0].bounds.x)
        assertEquals(0f, arranged[0].bounds.y)
        assertEquals(4f, arranged[1].bounds.x)
        assertEquals(8f, arranged[2].bounds.x)
        assertEquals(0f, arranged[2].bounds.y)
        assertEquals(0f, arranged[3].bounds.x)
        assertEquals(4f, arranged[3].bounds.y)
        assertTrue(CustomInputValidator.validate(result.profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun paddlesFlowAfterKeysAtMinimumSize() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("k-a", CustomSide.LEFT, "A"),
                button("b1", CustomSide.LEFT, 1),
                button("b0", CustomSide.LEFT, 0)
            )
        )

        val result = arrangeSide(profile, CustomSide.LEFT, AppleKeyboardFamily.APPLE_IIE) as ArrangeResult.Applied
        val left = result.profile.controls.filter { it.side == CustomSide.LEFT }
        val key = left.first { it.type == CustomControlType.KEY }
        val paddles = left
            .filter { it.type == CustomControlType.PADDLE_BUTTON }
            .sortedBy { it.bounds.x }

        assertEquals(4f, key.bounds.width)
        assertEquals(0f, key.bounds.x)
        assertEquals(0f, key.bounds.y)

        assertEquals(
            "B0 before B1",
            listOf(ControlSettings.PaddleButton(0), ControlSettings.PaddleButton(1)),
            paddles.map { it.settings }
        )
        paddles.forEach {
            assertEquals(4f, it.bounds.width)
            assertEquals(4f, it.bounds.height)
        }
        // Key takes first slot, paddles continue on same row
        assertEquals(4f, paddles[0].bounds.x)
        assertEquals(0f, paddles[0].bounds.y)
        assertEquals(8f, paddles[1].bounds.x)
        assertTrue(CustomInputValidator.validate(result.profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun dpadAndJoystickGetCenteredDedicatedRowsAtBottom() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("k-a", CustomSide.LEFT, "A"),
                joystick("stick", CustomSide.LEFT),
                dpad("pad", CustomSide.LEFT)
            )
        )

        val result = arrangeSide(profile, CustomSide.LEFT, AppleKeyboardFamily.APPLE_IIE) as ArrangeResult.Applied
        val left = result.profile.controls.filter { it.side == CustomSide.LEFT }
        val key = left.first { it.type == CustomControlType.KEY }
        val pad = left.first { it.type == CustomControlType.DPAD }
        val stick = left.first { it.type == CustomControlType.JOYSTICK }

        assertEquals(0f, key.bounds.y)
        assertEquals(9f, pad.bounds.width)
        assertEquals(9f, stick.bounds.width)
        // Centered on 12-unit strip: (12-9)/2 = 1.5
        assertEquals(1.5f, pad.bounds.x)
        assertEquals(1.5f, stick.bounds.x)
        assertEquals(4f, pad.bounds.y) // below the 4-tall key row
        assertEquals(13f, stick.bounds.y) // below D-pad (4 + 9)
        assertTrue(CustomInputValidator.validate(result.profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun oppositeSideIsUnchanged() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("left-a", CustomSide.LEFT, "A").copy(
                    bounds = LogicalBounds(5f, 10f, 3f, 3f)
                ),
                key("right-z", CustomSide.RIGHT, "Z").copy(
                    bounds = LogicalBounds(2f, 8f, 5f, 3f)
                )
            )
        )
        val rightBefore = profile.controls.first { it.side == CustomSide.RIGHT }

        val result = arrangeSide(profile, CustomSide.LEFT, AppleKeyboardFamily.APPLE_IIE) as ArrangeResult.Applied
        val rightAfter = result.profile.controls.first { it.side == CustomSide.RIGHT }
        val leftAfter = result.profile.controls.first { it.side == CustomSide.LEFT }

        assertEquals(rightBefore, rightAfter)
        assertEquals(0f, leftAfter.bounds.x)
        assertEquals(0f, leftAfter.bounds.y)
        assertEquals(4f, leftAfter.bounds.width)
    }

    @Test
    fun overflowAbortsWithoutChanges() {
        // 3 keys = 1 row × 4 height = 4, plus a 9-tall d-pad = 13 > 12 heightUnits
        val keys = ('A'..'C').map { ch ->
            key("k-$ch", CustomSide.LEFT, ch.toString())
        }
        val profile = CustomInputProfile(
            heightUnits = 12f,
            controls = keys + dpad("pad", CustomSide.LEFT)
        )

        val result = arrangeSide(profile, CustomSide.LEFT, AppleKeyboardFamily.APPLE_IIE)
        assertTrue(result is ArrangeResult.Overflow)
    }

    @Test
    fun emptySideIsNoOp() {
        val profile = CustomInputProfile(
            controls = listOf(key("right-a", CustomSide.RIGHT, "A"))
        )
        val result = arrangeSide(profile, CustomSide.LEFT, AppleKeyboardFamily.APPLE_IIE)
        assertEquals(ArrangeResult.Applied(profile), result)
    }

    @Test
    fun mouseControlsKeepTheirSizeAndStackUnderTheKeys() {
        val pad = CustomControl(
            id = "left-pad", side = CustomSide.LEFT,
            bounds = LogicalBounds(0f, 10f, 12f, 20f), settings = ControlSettings.Touchpad()
        )
        val profile = CustomInputProfile(controls = listOf(pad, key("left-a", CustomSide.LEFT, "A")))

        val arranged = (arrangeSide(profile, CustomSide.LEFT, AppleKeyboardFamily.APPLE_IIE) as ArrangeResult.Applied).profile
        val byId = arranged.controls.associateBy { it.id }

        assertEquals(LogicalBounds(0f, 0f, 4f, 4f), byId.getValue("left-a").bounds)
        assertEquals("its shape is the user's", LogicalBounds(0f, 4f, 12f, 20f), byId.getValue("left-pad").bounds)
    }

    private fun key(id: String, side: CustomSide, action: String) = CustomControl(
        id = id,
        side = side,
        bounds = LogicalBounds(1f, 1f, 4f, 3f),
        settings = ControlSettings.Key(action, text = action)
    )

    private fun dpad(id: String, side: CustomSide) = CustomControl(
        id = id,
        side = side,
        bounds = LogicalBounds(1f, 1f, 9f, 9f),
        settings = ControlSettings.Dpad()
    )

    private fun joystick(id: String, side: CustomSide) = CustomControl(
        id = id,
        side = side,
        bounds = LogicalBounds(1f, 1f, 9f, 9f),
        settings = ControlSettings.Joystick()
    )

    private fun button(id: String, side: CustomSide, index: Int) = CustomControl(
        id = id,
        side = side,
        bounds = LogicalBounds(1f, 1f, 4f, 4f),
        settings = ControlSettings.PaddleButton(index)
    )
}
