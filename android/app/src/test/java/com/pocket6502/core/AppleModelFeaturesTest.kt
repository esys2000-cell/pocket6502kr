package com.pocket6502.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each model has, which the menus show or leave out. */
class AppleModelFeaturesTest {
    @Test
    fun theIigsSwitchesItsMockingboardAndHasNoCrtModes() {
        assertEquals(
            "SYS → AUDIO switches the IIgs's Mockingboard (slot 4 in its Control Panel)",
            AppleModel.Mockingboard.CONTROL_PANEL, AppleModel.IIGS.mockingboard
        )
        assertFalse("VIEW leaves out VIDEO: KEGS ignores AppleWin's CRT modes", AppleModel.IIGS.hasVideoModes)
    }

    @Test
    fun everyOtherModelAlwaysHasBoth() {
        for (model in AppleModel.entries - AppleModel.IIGS) {
            assertEquals("$model always has a Mockingboard", AppleModel.Mockingboard.ALWAYS, model.mockingboard)
            assertTrue("$model has the CRT modes", model.hasVideoModes)
        }
    }

    @Test
    fun theMockingboardVolumeShowsWhileTheMockingboardIsIn() {
        for (model in AppleModel.entries - AppleModel.IIGS) {
            assertTrue(EmulatorUiState(appleModel = model).hasMockingboard)
        }
        val iigs = EmulatorUiState(appleModel = AppleModel.IIGS)
        assertFalse("not known yet (no IIgs has run)", iigs.hasMockingboard)
        assertFalse("slot 4 is the mouse port", iigs.copy(mockingboardOn = false).hasMockingboard)
        assertTrue("slot 4 is Your Card", iigs.copy(mockingboardOn = true).hasMockingboard)
    }
}
