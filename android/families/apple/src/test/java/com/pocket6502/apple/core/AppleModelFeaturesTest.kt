package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.SoundCardUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertTrue("VIEW leaves out VIDEO: KEGS ignores AppleWin's CRT modes", AppleModel.IIGS.videoModes == null)
        assertTrue("VIEW → BORDER: KEGS draws one", AppleModel.IIGS.hasBorder)
    }

    @Test
    fun everyOtherModelAlwaysHasTheMockingboardAndTheCrtModes() {
        for (model in AppleModel.entries - AppleModel.IIGS) {
            assertEquals("$model always has a Mockingboard", false, model.soundCard?.switched)
            assertEquals("$model has the CRT modes", VideoMode.entries, model.videoModes?.choices)
            assertFalse("$model has no border", model.hasBorder)
        }
    }

    @Test
    fun aModelOnItsOwnIsNamedAsAnApple() {
        assertEquals("Apple IIe Enhanced", AppleModel.IIE_ENHANCED.fullName)
        assertEquals("Apple IIgs", AppleModel.IIGS.fullName)
    }

    @Test
    fun theOriginalIIAndTheIIgsCantStartAProgram() {
        assertEquals(listOf(AppleModel.II, AppleModel.IIGS), AppleModel.entries.filter { !it.startsPrograms })
    }

    @Test
    fun theSoundCardVolumeShowsWhileTheCardIsIn() {
        for (model in AppleModel.entries - AppleModel.IIGS) {
            assertEquals(AppleSoundCards.MOCKINGBOARD, appleMachineUi(model).soundCardIn)
        }
        val iigs = appleMachineUi(AppleModel.IIGS)
        assertNull("not known yet (no IIgs has run)", iigs.soundCardIn)
        assertNull("slot 4 is the mouse port", iigs.copy(soundCard = SoundCardUi(on = false)).soundCardIn)
        assertEquals("slot 4 is Your Card", AppleSoundCards.IIGS_MOCKINGBOARD, iigs.copy(soundCard = SoundCardUi(on = true)).soundCardIn)
    }
}
