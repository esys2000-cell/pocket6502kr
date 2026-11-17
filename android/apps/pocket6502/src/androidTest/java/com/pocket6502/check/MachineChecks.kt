package com.pocket6502.check

import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.VideoMode
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MouseButtons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// One class per model: tools/check.bat lists them. The original II isn't
// here: its monitor doesn't boot disks at power-on, so PromptDisk can't
// bring it to BASIC.

/** AppleWin's models: no mouse, border or switchable sound card; its CRT colour modes. */
abstract class AppleWinCheck(model: AppleModel) : EngineCheck(model) {

    @Test
    fun hasAppleWinsCapabilities() {
        val capabilities = machine.capabilities
        assertNull("mouse", capabilities.mouse)
        assertNull("border", capabilities.border)
        assertNull("sound card switch", capabilities.soundCardSwitch)
        assertNotNull("video modes", capabilities.videoModes)
        assertNotNull("START A PROGRAM", capabilities.programStart)
        assertTrue("reset starts the disks", machine.controller.resetStartsDisks)
        assertEquals("frame size", FrameSize(560, 384), machine.frameSize())
    }

    @Test
    fun takesEveryVideoMode() {
        val modes = required(machine.capabilities.videoModes, "video modes")
        for (mode in VideoMode.entries) assertTrue("${mode.label} refused", modes.set(mode.index) >= 0)
        machine.printAndExpect("5*5", "25")
    }
}

class IIPlusCheck : AppleWinCheck(AppleModel.II_PLUS)
class IIeOriginalCheck : AppleWinCheck(AppleModel.IIE_ORIGINAL)
class IIeEnhancedCheck : AppleWinCheck(AppleModel.IIE_ENHANCED)

/** KEGS: a mouse, a border that hides, a sound card switched in the Control Panel. */
class IIgsCheck : EngineCheck(AppleModel.IIGS) {

    @Test
    fun hasKegsCapabilities() {
        val capabilities = machine.capabilities
        assertEquals("mouse buttons", 1, required(capabilities.mouse, "mouse").buttons)
        assertNotNull("border", capabilities.border)
        assertNull("video modes", capabilities.videoModes)
        assertNull("START A PROGRAM", capabilities.programStart)
        assertTrue("reset restarts instead", !machine.controller.resetStartsDisks)
        assertNotNull("sound card known once running", required(capabilities.soundCardSwitch, "sound card switch").isOn())
    }

    @Test
    fun borderHidesAndShows() {
        val border = required(machine.capabilities.border, "border")
        for (show in listOf(false, true)) {
            border.show(show)
            val frame = machine.copyFrame(machine.controller.frameSize(AppleModel.IIGS, show))
            assertEquals("frame with border ${if (show) "shown" else "hidden"}", frame.expected, frame.answer)
        }
    }

    @Test
    fun mouseMovesWithoutHarm() {
        val mouse = required(machine.capabilities.mouse, "mouse")
        mouse.sync()
        mouse.move(10, 10, MouseButtons.NONE)
        mouse.move(0, 0, MouseButtons.PRIMARY)
        mouse.move(0, 0, MouseButtons.NONE)
        machine.printAndExpect("8*8", "64")
    }
}
