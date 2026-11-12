package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceControlsTest {
    @Test
    fun eachMouseButtonIsNamedByItsIndex() {
        val twoButtons = DeviceControls(
            "MOUSE", setOf(PortInput.Mouse), listOf(DeviceControlNames.LEFT_BUTTON, DeviceControlNames.RIGHT_BUTTON)
        )
        assertEquals("RIGHT\nBUTTON", twoButtons.mouseButton(1))
        assertEquals("MOUSE\nBUTTON", DeviceControls.MOUSE.mouseButton(0))
    }

    @Test(expected = IllegalStateException::class)
    fun aButtonTheMouseHasntGotHasNoName() {
        DeviceControls.MOUSE.mouseButton(1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aMouseHasAtLeastOneButton() {
        DeviceControls("MOUSE", setOf(PortInput.Mouse))
    }

    @Test(expected = IllegalArgumentException::class)
    fun withoutTheMouseThereAreNoMouseButtons() {
        DeviceControls("PADDLES", setOf(PortInput.Dial), listOf(DeviceControlNames.MOUSE_BUTTON))
    }
}
