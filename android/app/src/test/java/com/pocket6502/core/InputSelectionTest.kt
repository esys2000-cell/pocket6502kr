package com.pocket6502.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputSelectionTest {

    private val split = InputSelection.of(InputMode.VIEWPORT_KEYBOARD, keysHidden = false, returnMode = null)
    private val custom = InputSelection.of(InputMode.CUSTOM, keysHidden = false, returnMode = null)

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
        val pulled = custom.keyboardButton(customAvailable = true)
        assertEquals(InputMode.FULL_KEYBOARD, pulled.mode)
        assertTrue(pulled.keysShowing)
        assertEquals(InputMode.CUSTOM, pulled.returnMode)
        val back = pulled.keyboardButton(customAvailable = true)
        assertEquals(custom, back)
    }

    @Test
    fun theButtonPullsDownFromSplitAndGoesBack() {
        val back = split.keyboardButton(customAvailable = true).keyboardButton(customAvailable = true)
        assertEquals(split, back)
    }

    @Test
    fun pullingDownAlwaysShowsTheKeys() {
        val hiddenBefore = InputSelection.of(InputMode.CUSTOM, keysHidden = true, returnMode = null)
        assertTrue(hiddenBefore.keyboardButton(customAvailable = true).keysShowing)
    }

    @Test
    fun aDeletedProfileGoesBackToSplit() {
        val pulled = custom.keyboardButton(customAvailable = true)
        val back = pulled.keyboardButton(customAvailable = false)
        assertEquals(InputMode.VIEWPORT_KEYBOARD, back.mode)
        assertNull(back.returnMode)
    }

    @Test
    fun inAFullChosenInInputTheButtonHidesAndShowsTheKeys() {
        val full = custom.chooseFull()
        assertTrue(full.keysShowing)
        val hidden = full.keyboardButton(customAvailable = true)
        assertEquals(InputMode.FULL_KEYBOARD, hidden.mode)
        assertTrue(hidden.keysHidden)
        val shown = hidden.keyboardButton(customAvailable = true)
        assertTrue(shown.keysShowing)
    }

    @Test
    fun theOldBugCustomThenInputFullThenButtonStaysFull() {
        // Used to drop to SPLIT: INPUT → FULL never goes back.
        val afterButton = custom.chooseFull().keyboardButton(customAvailable = true)
        assertEquals(InputMode.FULL_KEYBOARD, afterButton.mode)
    }

    @Test
    fun choosingFullFromAPulledDownKeyboardStopsTheGoingBack() {
        val pulled = custom.keyboardButton(customAvailable = true)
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
        val pulled = custom.keyboardButton(customAvailable = true)
        assertNull(pulled.chooseSplit().returnMode)
        assertNull(pulled.chooseCustom().returnMode)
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
        assertEquals(InputMode.VIEWPORT_KEYBOARD, custom.familyChanged().mode)
        val pulled = custom.keyboardButton(customAvailable = true).familyChanged()
        assertEquals(InputMode.FULL_KEYBOARD, pulled.mode)
        assertEquals(InputMode.VIEWPORT_KEYBOARD, pulled.returnMode)
        assertEquals(split, split.familyChanged())
    }

    @Test
    fun aMissingProfileOnlyAffectsCustom() {
        assertEquals(InputMode.VIEWPORT_KEYBOARD, custom.customProfileMissing().mode)
        val full = custom.chooseFull()
        assertEquals(full, full.customProfileMissing())
    }

    @Test
    fun aSaveWithTheKeyboardPulledDownComesBackPulledDown() {
        val restored = InputSelection.FIRST_LAUNCH.restored("FULL_KEYBOARD", "CUSTOM")
        assertEquals(InputMode.FULL_KEYBOARD, restored.mode)
        assertEquals(InputMode.CUSTOM, restored.returnMode)
        assertTrue(restored.keysShowing)
        assertTrue(restored.usesCustom)
    }

    @Test
    fun anOldSaveWithoutTheReturnModeRestoresTheInputOnly() {
        val restored = custom.restored("FULL_KEYBOARD", null)
        assertEquals(InputMode.FULL_KEYBOARD, restored.mode)
        assertFalse(restored.pulledDown)
        assertFalse(restored.usesCustom)
    }

    @Test
    fun aSaveWithAnUnknownInputKeepsTheCurrentOne() {
        assertEquals(custom, custom.restored("JOYPAD", null))
        assertEquals(custom, custom.restored(null, "CUSTOM"))
    }

    @Test
    fun onlyFullGoesBackAndNeverToFull() {
        assertNull(InputSelection.of(InputMode.CUSTOM, false, InputMode.VIEWPORT_KEYBOARD).returnMode)
        assertNull(InputSelection.of(InputMode.FULL_KEYBOARD, false, InputMode.FULL_KEYBOARD).returnMode)
        assertNull(custom.restored("CUSTOM", "VIEWPORT_KEYBOARD").returnMode)
    }

    @Test
    fun unknownNamesParseAsNull() {
        assertNull(InputSelection.parse("JOYPAD"))
        assertNull(InputSelection.parse(null))
        assertEquals(InputMode.CUSTOM, InputSelection.parse("CUSTOM"))
    }
}
