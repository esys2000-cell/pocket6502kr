package com.pocket6502.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each model has, which the menus show or leave out. */
class AppleModelFeaturesTest {
    @Test
    fun theIigsSwitchesItsMockingboardAndHasNoCrtModesButABorder() {
        assertEquals(
            "SYS → AUDIO switches the IIgs's Mockingboard (slot 4 in its Control Panel)",
            true, AppleModel.IIGS.soundCard?.switched
        )
        assertTrue("VIEW leaves out VIDEO: KEGS ignores AppleWin's CRT modes", AppleModel.IIGS.videoModes.isEmpty())
        assertTrue("VIEW → BORDER: KEGS draws one", AppleModel.IIGS.hasBorder)
    }

    @Test
    fun everyOtherModelAlwaysHasTheMockingboardAndTheCrtModes() {
        for (model in AppleModel.entries - AppleModel.IIGS) {
            assertEquals("$model always has a Mockingboard", false, model.soundCard?.switched)
            assertEquals("$model has the CRT modes", VideoMode.entries, model.videoModes)
            assertFalse("$model has no border", model.hasBorder)
        }
    }

    @Test
    fun theOriginalIIAndTheIIgsCantStartAProgram() {
        assertEquals(listOf(AppleModel.II, AppleModel.IIGS), AppleModel.entries.filter { !it.startsPrograms })
    }

    @Test
    fun theSoundCardVolumeShowsWhileTheCardIsIn() {
        for (model in AppleModel.entries - AppleModel.IIGS) {
            assertTrue(appleUiState(model).hasSoundCard)
        }
        val iigs = appleUiState(AppleModel.IIGS)
        assertFalse("not known yet (no IIgs has run)", iigs.hasSoundCard)
        assertFalse("slot 4 is the mouse port", iigs.copy(soundCard = SoundCardUi(on = false)).hasSoundCard)
        assertTrue("slot 4 is Your Card", iigs.copy(soundCard = SoundCardUi(on = true)).hasSoundCard)
    }
}
