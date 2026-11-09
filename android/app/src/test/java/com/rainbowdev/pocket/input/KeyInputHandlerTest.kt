package com.rainbowdev.pocket.input

import com.pocket6502.input.AppleKeyCodes
import com.pocket6502.input.AppleKeyboardFamily
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.input.FakeInputEngine.Call
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How key presses, fire buttons and the joystick reach the emulator. These
 * describe the behaviour before physical keyboards and controllers were
 * added, so those features can't change it by accident.
 */
class KeyInputHandlerTest {
    private val engine = FakeInputEngine()
    private var family = AppleKeyboardFamily.APPLE_IIE
    private var buzzes = 0
    private val input = KeyInputHandler(engine, { family }, touchHaptic = { buzzes++ })

    private fun key(action: String) = KeyDef(id = "k-$action", text = action, action = action)

    private fun press(token: Long, action: String) = input.pressKey(token, key(action))
    private fun release(token: Long) = input.releaseKey(token)

    // --- Keys --------------------------------------------------------------

    @Test
    fun letterIsSentUpperCaseWhileCapsLockIsOn() {
        press(1, "A")
        assertEquals(listOf(Call.KeyDown(1, 'A'.code)), engine.inputCalls)
    }

    @Test
    fun capsLockOffSendsLowerCaseOnTheIIe() {
        press(1, "CAPS")
        press(2, "A")
        assertFalse(input.capsLockActive)
        assertEquals(listOf(Call.CapsLock(false), Call.KeyDown(2, 'a'.code)), engine.inputCalls)
    }

    @Test
    fun appleIIHasNoCapsLockAndStaysUpperCase() {
        family = AppleKeyboardFamily.APPLE_II
        press(1, "CAPS")
        press(2, "A")
        assertTrue(input.capsLockActive)
        assertEquals(listOf(Call.KeyDown(2, 'A'.code)), engine.inputCalls)
    }

    @Test
    fun textTypedForYouIsInCapitalsUnlessCapsLockIsOffOnTheIIe() {
        assertTrue(input.typesCapitals)
        press(1, "CAPS")
        assertFalse(input.typesCapitals)
        family = AppleKeyboardFamily.APPLE_II   // no lower case at all
        assertTrue(input.typesCapitals)
    }

    @Test
    fun capsIsOnlyOnTheIIe() {
        assertTrue(input.isSupported("CAPS"))
        family = AppleKeyboardFamily.APPLE_II
        assertFalse(input.isSupported("CAPS"))
        assertTrue(input.isSupported("A"))
    }

    @Test
    fun namedKeysSendTheirAppleCodes() {
        listOf(
            "←" to AppleKeyCodes.LEFT_ARROW,
            "→" to AppleKeyCodes.RIGHT_ARROW,
            "↑" to AppleKeyCodes.UP_ARROW,
            "↓" to AppleKeyCodes.DOWN_ARROW,
            "SPC" to AppleKeyCodes.SPACE,
            "RET" to AppleKeyCodes.RETURN,
            "ESC" to AppleKeyCodes.ESCAPE,
            "TAB" to AppleKeyCodes.TAB,
            "DEL" to AppleKeyCodes.DELETE
        ).forEachIndexed { index, (action, code) ->
            engine.inputCalls.clear()
            press(index.toLong() + 1, action)
            assertEquals(action, listOf(Call.KeyDown(index.toLong() + 1, code)), engine.inputCalls)
        }
    }

    @Test
    fun keyMissingOnThisModelIsIgnored() {
        // The Apple II has no up arrow.
        family = AppleKeyboardFamily.APPLE_II
        press(1, "↑")
        assertEquals(emptyList<Call>(), engine.inputCalls)
    }

    @Test
    fun releasingAKeyLetsGoOfThatPress() {
        press(7, "A")
        release(7)
        assertEquals(Call.KeyUp(7), engine.inputCalls.last())
    }

    @Test
    fun noneDoesNothing() {
        press(1, "NONE")
        release(1)
        assertEquals(emptyList<Call>(), engine.inputCalls)
    }

    // --- Shift and Ctrl ----------------------------------------------------

    @Test
    fun heldShiftSendsTheShiftedCharacter() {
        press(1, "LSHIFT")
        press(2, "1")
        assertEquals(
            listOf(Call.KeyDown(1, 0x101), Call.KeyDown(2, '!'.code)),
            engine.inputCalls
        )
        assertEquals(setOf("LSHIFT"), input.activeShiftKeys)
    }

    @Test
    fun heldCtrlSendsTheControlCode() {
        press(1, "CTRL")
        press(2, "S")
        assertEquals(Call.KeyDown(2, 0x13), engine.inputCalls.last())
        assertTrue(input.ctrlActive)
    }

    @Test
    fun releasingShiftStopsShifting() {
        press(1, "RSHIFT")
        release(1)
        press(2, "1")
        assertEquals(Call.KeyDown(2, '1'.code), engine.inputCalls.last())
        assertTrue(input.activeShiftKeys.isEmpty())
    }

    // --- Fire buttons and Apple keys --------------------------------------

    @Test
    fun fireButtonStaysDownUntilEveryHolderLetsGo() {
        // Two things hold button 0, e.g. a B0 button and a controller.
        input.setPaddleButtonMaskSource(1, "controller", true)
        input.setPaddleButtonMaskSource(1, "b0-button", true)
        input.setPaddleButtonMaskSource(1, "controller", false)
        assertEquals(listOf(Call.PaddleButtons(1)), engine.inputCalls)

        input.setPaddleButtonMaskSource(1, "b0-button", false)
        assertEquals(listOf(Call.PaddleButtons(1), Call.PaddleButtons(0)), engine.inputCalls)
    }

    @Test
    fun bothFireButtonsCanBeHeldAtOnce() {
        input.setPaddleButtonMaskSource(0b11, "b0+b1", true)
        assertEquals(listOf(Call.PaddleButtons(0b11)), engine.inputCalls)
    }

    @Test
    fun aKeyComesUpAsItWentDownWhenTheKeyboardChangedMeanwhile() {
        // The II has no Open Apple and no TAB: their releases still undo the IIe's presses.
        press(1, "OPEN_APPLE")
        press(2, "TAB")
        family = AppleKeyboardFamily.APPLE_II
        release(1)
        release(2)
        assertEquals(
            listOf(Call.AppleKeys(0b01), Call.KeyDown(2, AppleKeyCodes.TAB), Call.AppleKeys(0), Call.KeyUp(2)),
            engine.inputCalls
        )
    }

    @Test
    fun aReleaseWithNoPressDoesNothing() {
        press(1, "NONE")
        release(1)
        release(2)
        assertEquals(emptyList<Call>(), engine.inputCalls)
    }

    @Test
    fun aButtonPastTheSecondIsHeldLikeTheOthers() {
        input.setPaddleButtonMaskSource(0b100, "third", true)
        input.setPaddleButtonMaskSource(0b101, "both", true)
        input.setPaddleButtonMaskSource(0b100, "third", false)
        input.setPaddleButtonMaskSource(0b101, "both", false)
        assertEquals(
            listOf(Call.PaddleButtons(0b100), Call.PaddleButtons(0b101), Call.PaddleButtons(0)),
            engine.inputCalls
        )
    }

    @Test
    fun appleKeysAreKeysNotFireButtons() {
        // The engine decides what they are: the IIe's fire buttons, the IIgs's
        // Command and Option. A fire button held meanwhile stays apart.
        press(1, "OPEN_APPLE")
        input.setPaddleButtonMaskSource(1, "b0-button", true)
        press(2, "SOLID_APPLE")
        release(1)
        assertEquals(
            listOf(
                Call.AppleKeys(0b01),
                Call.PaddleButtons(1),
                Call.AppleKeys(0b11),
                Call.AppleKeys(0b10)
            ),
            engine.inputCalls
        )
    }

    // --- RESET -------------------------------------------------------------

    @Test
    fun resetAloneIsJustTheResetKey() {
        press(1, "RESET")
        assertEquals(listOf(Call.KeyDown(1, AppleKeyCodes.RESET)), engine.inputCalls)
    }

    @Test
    fun ctrlAndResetIsACtrlReset() {
        press(1, "CTRL")
        press(2, "RESET")
        assertEquals(Call.KeyDown(2, AppleKeyCodes.CTRL_RESET), engine.inputCalls.last())
    }

    @Test
    fun ctrlPrintScreenIsACtrlResetAndPrintScreenAloneIsAndroids() {
        val printScreen = android.view.KeyEvent.KEYCODE_SYSRQ
        assertFalse(input.physicalKeyDown(printScreen, 0, false, false))
        assertTrue(input.physicalKeyDown(printScreen, 0, true, false))
        assertEquals(AppleKeyCodes.CTRL_RESET, (engine.inputCalls.single() as Call.KeyDown).code)
    }

    // --- Joystick ----------------------------------------------------------

    @Test
    fun joystickFollowsItsHolderAndCentresWhenLetGo() {
        input.setPaddleAxesSource("touch:stick", 0.5f, -0.25f)
        input.releasePaddleAxesSource("touch:stick")
        assertEquals(
            listOf(Call.PaddleAxes(0.5f, -0.25f), Call.PaddleAxes(0f, 0f)),
            engine.inputCalls
        )
    }

    @Test
    fun newestJoystickHolderWinsAndTheOtherTakesOverWhenItLetsGo() {
        // A touch stick and (later) a controller stick, held together.
        input.setPaddleAxesSource("touch:stick", 0.5f, 0f)
        input.setPaddleAxesSource("controller", 0f, 1f)
        input.releasePaddleAxesSource("controller")
        assertEquals(Call.PaddleAxes(0.5f, 0f), engine.inputCalls.last())

        input.releasePaddleAxesSource("touch:stick")
        assertEquals(Call.PaddleAxes(0f, 0f), engine.inputCalls.last())
    }

    @Test
    fun lettingGoOfAStickThatWasntHeldDoesNothing() {
        input.releasePaddleAxesSource("touch:stick")
        assertEquals(emptyList<Call>(), engine.inputCalls)
    }

    // --- Physical keyboard -------------------------------------------------

    @Test
    fun physicalKeyPressesAndReleasesItsOwnKey() {
        assertTrue(input.physicalKeyDown(android.view.KeyEvent.KEYCODE_A, 'a'.code, false, false))
        val down = engine.inputCalls.single() as Call.KeyDown
        assertEquals('A'.code, down.code)

        assertTrue(input.physicalKeyUp(android.view.KeyEvent.KEYCODE_A))
        assertEquals(Call.KeyUp(down.token), engine.inputCalls.last())
    }

    @Test
    fun physicalKeyRepeatsAreTakenButIgnored() {
        input.physicalKeyDown(android.view.KeyEvent.KEYCODE_A, 'a'.code, false, false)
        assertTrue(input.physicalKeyDown(android.view.KeyEvent.KEYCODE_A, 'a'.code, false, true))
        assertEquals(1, engine.inputCalls.size)
    }

    @Test
    fun systemKeysAreLeftForAndroid() {
        assertFalse(input.physicalKeyDown(android.view.KeyEvent.KEYCODE_VOLUME_UP, 0, false, false))
        assertFalse(input.physicalKeyUp(android.view.KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(emptyList<Call>(), engine.inputCalls)
    }

    @Test
    fun altHoldsTheAppleKeyAlongsideTouch() {
        input.physicalKeyDown(android.view.KeyEvent.KEYCODE_ALT_LEFT, 0, false, false)
        press(1, "OPEN_APPLE")
        input.physicalKeyUp(android.view.KeyEvent.KEYCODE_ALT_LEFT)
        assertEquals(listOf(Call.AppleKeys(1)), engine.inputCalls)
    }

    @Test
    fun keyHeldThroughCancelDoesntPressAgainOrLeak() {
        input.physicalKeyDown(android.view.KeyEvent.KEYCODE_A, 'a'.code, false, false)
        input.cancelAll()
        engine.inputCalls.clear()

        // Still taken (not passed to Android), but presses nothing.
        assertTrue(input.physicalKeyUp(android.view.KeyEvent.KEYCODE_A))
        assertEquals(emptyList<Call>(), engine.inputCalls)
    }

    // --- Haptics -----------------------------------------------------------

    @Test
    fun touchKeysAndButtonsBuzzOnPressOnly() {
        press(1, "A")
        release(1)
        press(2, "LSHIFT")
        press(3, "OPEN_APPLE")
        input.setPaddleButtonMaskSource(2, "b1", true)
        input.setPaddleButtonMaskSource(2, "b1", false)
        assertEquals(4, buzzes)
    }

    @Test
    fun keysThatDoNothingDontBuzz() {
        press(1, "NONE")
        family = AppleKeyboardFamily.APPLE_II
        press(2, "↑")
        assertEquals(0, buzzes)
    }

    @Test
    fun joystickBuzzesOnceWhenItLeavesTheCentre() {
        input.setPaddleAxesSource("touch:stick", 0f, 0f) // still in the dead zone
        input.setPaddleAxesSource("touch:stick", 0.3f, 0f)
        input.setPaddleAxesSource("touch:stick", 0.9f, 0.2f)
        assertEquals(1, buzzes)

        input.setPaddleAxesSource("touch:stick", 0f, 0f) // back to the centre
        input.setPaddleAxesSource("touch:stick", -0.5f, 0f)
        assertEquals(2, buzzes)
    }

    @Test
    fun physicalKeyboardNeverBuzzes() {
        input.physicalKeyDown(android.view.KeyEvent.KEYCODE_A, 'a'.code, false, false)
        input.physicalKeyDown(android.view.KeyEvent.KEYCODE_ALT_LEFT, 0, false, false)
        assertEquals(0, buzzes)
    }

    // --- Cancel ------------------------------------------------------------

    @Test
    fun cancelLetsGoOfEverything() {
        press(1, "LSHIFT")
        input.setPaddleButtonMaskSource(1, "b0", true)
        input.setPaddleAxesSource("touch:stick", 1f, 0f)
        val epoch = input.cancellationEpoch
        engine.inputCalls.clear()

        input.cancelAll()

        assertEquals(
            listOf(
                Call.KeyUp(1),
                Call.ReleaseAll,
                Call.PaddleAxes(0f, 0f),
                Call.PaddleButtons(0),
                Call.AppleKeys(0)
            ),
            engine.inputCalls
        )
        assertTrue(input.activeShiftKeys.isEmpty())
        assertEquals(epoch + 1, input.cancellationEpoch)
    }

    @Test
    fun afterCancelOldHoldersAreForgotten() {
        input.setPaddleButtonMaskSource(1, "b0", true)
        input.setPaddleAxesSource("touch:stick", 1f, 0f)
        input.cancelAll()
        engine.inputCalls.clear()

        // The button was cleared, so pressing it again sends it again.
        input.setPaddleButtonMaskSource(1, "b1", true)
        input.releasePaddleAxesSource("touch:stick")
        assertEquals(listOf(Call.PaddleButtons(1)), engine.inputCalls)
    }
}
