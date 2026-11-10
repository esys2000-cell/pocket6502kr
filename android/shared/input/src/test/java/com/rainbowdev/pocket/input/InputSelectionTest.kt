package com.rainbowdev.pocket.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputSelectionTest {

    private val split = InputSelection.of(InputMode.SPLIT, keysHidden = false, returnMode = null)
    private val touchscreen = InputSelection.of(InputMode.TOUCHSCREEN, keysHidden = false, returnMode = null)

    @Test
    fun firstLaunchIsFullWithTheKeysHidden() {
        val first = InputSelection.FIRST_LAUNCH
        assertEquals(InputMode.FULL_KEYBOARD, first.mode)
        assertTrue(first.keysHidden)
        assertFalse(first.keysShowing)
        assertFalse(first.pulledDown)
    }

    @Test
    fun ultimaVCustomPullDownTypeAndBack() {
        val pulled = touchscreen.keyboardButton(profileAvailable = true)
        assertEquals(InputMode.FULL_KEYBOARD, pulled.mode)
        assertTrue(pulled.keysShowing)
        assertEquals(InputMode.TOUCHSCREEN, pulled.returnMode)
        val back = pulled.keyboardButton(profileAvailable = true)
        assertEquals(touchscreen, back)
    }

    @Test
    fun theButtonPullsDownFromSplitAndGoesBack() {
        val back = split.keyboardButton(profileAvailable = true).keyboardButton(profileAvailable = true)
        assertEquals(split, back)
    }

    @Test
    fun theButtonPullsDownFromWordsAndGoesBack() {
        val start = split.chooseWords()
        val pulled = start.keyboardButton(profileAvailable = false)
        assertEquals(InputMode.FULL_KEYBOARD, pulled.mode)
        assertEquals(InputMode.WORDS, pulled.returnMode)
        assertEquals(start, pulled.keyboardButton(profileAvailable = false))
    }

    @Test
    fun pullingDownAlwaysShowsTheKeys() {
        val hiddenBefore = InputSelection.of(InputMode.TOUCHSCREEN, keysHidden = true, returnMode = null)
        assertTrue(hiddenBefore.keyboardButton(profileAvailable = true).keysShowing)
    }

    @Test
    fun aDeletedProfileGoesBackToSplit() {
        val pulled = touchscreen.keyboardButton(profileAvailable = true)
        val back = pulled.keyboardButton(profileAvailable = false)
        assertEquals(InputMode.SPLIT, back.mode)
        assertNull(back.returnMode)
    }

    @Test
    fun inAFullChosenInInputTheButtonHidesAndShowsTheKeys() {
        val full = touchscreen.chooseFull()
        assertTrue(full.keysShowing)
        val hidden = full.keyboardButton(profileAvailable = true)
        assertEquals(InputMode.FULL_KEYBOARD, hidden.mode)
        assertTrue(hidden.keysHidden)
        val shown = hidden.keyboardButton(profileAvailable = true)
        assertTrue(shown.keysShowing)
    }

    @Test
    fun theOldBugCustomThenInputFullThenButtonStaysFull() {
        // Used to drop to SPLIT: INPUT → FULL never goes back.
        val afterButton = touchscreen.chooseFull().keyboardButton(profileAvailable = true)
        assertEquals(InputMode.FULL_KEYBOARD, afterButton.mode)
    }

    @Test
    fun choosingFullFromAPulledDownKeyboardStopsTheGoingBack() {
        val pulled = touchscreen.keyboardButton(profileAvailable = true)
        val chosen = pulled.chooseFull()
        assertFalse(chosen.pulledDown)
        assertTrue(chosen.keysShowing)
    }

    @Test
    fun choosingFullShowsHiddenKeys() {
        assertTrue(InputSelection.FIRST_LAUNCH.chooseFull().keysShowing)
    }

    @Test
    fun choosingAnotherInputStopsTheGoingBack() {
        val pulled = touchscreen.keyboardButton(profileAvailable = true)
        assertNull(pulled.chooseSplit().returnMode)
        assertNull(pulled.chooseTouchscreen().returnMode)
    }

    @Test
    fun leavingAndComingBackKeepsFullsHiddenKeys() {
        // Hidden in a chosen FULL, then SPLIT, then INPUT → FULL shows them again.
        val hiddenFull = InputSelection.FIRST_LAUNCH
        assertTrue(hiddenFull.chooseSplit().keysHidden)
        assertTrue(hiddenFull.chooseSplit().chooseFull().keysShowing)
    }

    @Test
    fun aFamilyChangeTurnsCustomIntoSplitInUseOrToGoBackTo() {
        assertEquals(InputMode.SPLIT, touchscreen.familyChanged().mode)
        val pulled = touchscreen.keyboardButton(profileAvailable = true).familyChanged()
        assertEquals(InputMode.FULL_KEYBOARD, pulled.mode)
        assertEquals(InputMode.SPLIT, pulled.returnMode)
        assertEquals(split, split.familyChanged())
    }

    @Test
    fun aMissingProfileOnlyAffectsCustom() {
        assertEquals(InputMode.SPLIT, touchscreen.profileMissing().mode)
        val full = touchscreen.chooseFull()
        assertEquals(full, full.profileMissing())
    }

    @Test
    fun aSaveWithTheKeyboardPulledDownComesBackPulledDown() {
        val restored = InputSelection.FIRST_LAUNCH.restored("FULL_KEYBOARD", "TOUCHSCREEN")
        assertEquals(InputMode.FULL_KEYBOARD, restored.mode)
        assertEquals(InputMode.TOUCHSCREEN, restored.returnMode)
        assertTrue(restored.keysShowing)
        assertTrue(restored.usesProfile)
    }

    @Test
    fun anOldSaveWithoutTheReturnModeRestoresTheInputOnly() {
        val restored = touchscreen.restored("FULL_KEYBOARD", null)
        assertEquals(InputMode.FULL_KEYBOARD, restored.mode)
        assertFalse(restored.pulledDown)
        assertFalse(restored.usesProfile)
    }

    @Test
    fun aSaveWithAnUnknownInputKeepsTheCurrentOne() {
        assertEquals(touchscreen, touchscreen.restored("JOYPAD", null))
        assertEquals(touchscreen, touchscreen.restored(null, "TOUCHSCREEN"))
    }

    @Test
    fun onlyFullGoesBackAndNeverToFull() {
        assertNull(InputSelection.of(InputMode.TOUCHSCREEN, false, InputMode.SPLIT).returnMode)
        assertNull(InputSelection.of(InputMode.FULL_KEYBOARD, false, InputMode.FULL_KEYBOARD).returnMode)
        assertNull(touchscreen.restored("TOUCHSCREEN", "SPLIT").returnMode)
    }

    @Test
    fun unknownNamesParseAsNull() {
        assertNull(InputSelection.parse("JOYPAD"))
        assertNull(InputSelection.parse(null))
        assertEquals(InputMode.TOUCHSCREEN, InputSelection.parse("TOUCHSCREEN"))
        assertEquals(InputMode.CONTROLLER, InputSelection.parse("CONTROLLER"))
    }

    @Test
    fun saveStatesFromBeforeTheRenameStillSayCustom() {
        val pulled = InputSelection.FIRST_LAUNCH.restored("FULL_KEYBOARD", "CUSTOM")
        assertEquals(InputMode.TOUCHSCREEN, pulled.returnMode)
        assertEquals(InputMode.TOUCHSCREEN, InputSelection.FIRST_LAUNCH.restored("CUSTOM", null).mode)
        assertEquals(InputMode.SPLIT, InputSelection.FIRST_LAUNCH.restored("VIEWPORT_KEYBOARD", null).mode)
    }

    @Test
    fun settingsAreReadByTheCurrentNameOnly() {
        // Settings step 2 renames CUSTOM in the settings file before it's read.
        assertNull(InputSelection.parse("CUSTOM"))
        // And step 5 renames VIEWPORT_KEYBOARD.
        assertNull(InputSelection.parse("VIEWPORT_KEYBOARD"))
    }

    private val controller = InputSelection.of(InputMode.CONTROLLER, keysHidden = false, returnMode = null)

    @Test
    fun controllerAndTouchscreenAreEitherOr() {
        assertEquals(InputMode.CONTROLLER, touchscreen.chooseController().mode)
        assertEquals(InputMode.TOUCHSCREEN, controller.chooseTouchscreen().mode)
    }

    @Test
    fun puttingAProfileToUseKeepsControllerOrTouchscreen() {
        assertEquals(controller, controller.playProfile())
        assertEquals(touchscreen, touchscreen.playProfile())
        assertEquals(InputMode.TOUCHSCREEN, split.playProfile().mode)
        assertEquals(InputMode.TOUCHSCREEN, InputSelection.FIRST_LAUNCH.playProfile().mode)
    }

    @Test
    fun theKeyboardButtonGoesBackToControllerEvenWithoutAProfile() {
        val pulled = controller.keyboardButton(profileAvailable = false)
        assertEquals(InputMode.FULL_KEYBOARD, pulled.mode)
        assertEquals(InputMode.CONTROLLER, pulled.returnMode)
        assertEquals(controller, pulled.keyboardButton(profileAvailable = false))
    }

    @Test
    fun controllerSurvivesAFamilyChangeAndAMissingProfile() {
        assertEquals(controller, controller.familyChanged())
        assertEquals(controller, controller.profileMissing())
        val pulled = controller.keyboardButton(profileAvailable = true)
        assertEquals(pulled, pulled.familyChanged())
    }

    @Test
    fun aSaveInControllerBringsItsProfileBack() {
        assertTrue(controller.usesProfile)
        assertTrue(controller.keyboardButton(profileAvailable = true).usesProfile)
    }
}
