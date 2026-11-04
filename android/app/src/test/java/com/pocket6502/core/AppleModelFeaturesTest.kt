package com.pocket6502.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each model has, which the menus show or leave out. */
class AppleModelFeaturesTest {
    @Test
    fun theIigsMenusLeaveOutMockingboardVolumeAndCrtModes() {
        assertFalse("SYS → AUDIO leaves out MOCKINGBOARD: its volume doesn't reach KEGS", AppleModel.IIGS.hasMockingboard)
        assertFalse("VIEW leaves out VIDEO: KEGS ignores AppleWin's CRT modes", AppleModel.IIGS.hasVideoModes)
    }

    @Test
    fun everyOtherModelHasBoth() {
        for (model in AppleModel.entries - AppleModel.IIGS) {
            assertTrue("$model has a Mockingboard", model.hasMockingboard)
            assertTrue("$model has the CRT modes", model.hasVideoModes)
        }
    }
}
