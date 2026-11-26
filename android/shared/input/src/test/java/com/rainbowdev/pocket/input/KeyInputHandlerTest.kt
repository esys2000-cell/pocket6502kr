package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.KeyActionBehavior
import com.rainbowdev.pocket.core.KeyActionCategory
import com.rainbowdev.pocket.core.KeyActionMetadata
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyActions
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.OrbKeyCodes
import com.rainbowdev.pocket.core.OrbKeyboard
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
    private var family = OrbKeyboard.FULL
    private var buzzes = 0
    private val ticker = ManualTicker()
    private val input = KeyInputHandler(engine, { family }, touchHaptic = { buzzes++ }, ticker = ticker)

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
    fun aKeyboardWithoutLowerCaseHasNoCapsLockAndStaysUpperCase() {
        family = OrbKeyboard.SMALL
        press(1, "CAPS")
        press(2, "A")
        assertTrue(input.capsLockActive)
        assertEquals(listOf(Call.KeyDown(2, 'A'.code)), engine.inputCalls)
    }

    @Test
    fun textTypedForYouIsInCapitalsUnlessCapsLockIsOffOnTheIIe() {
        assertTrue(input.typesCapitals(family.now))
        press(1, "CAPS")
        assertFalse(input.typesCapitals(family.now))
        family = OrbKeyboard.SMALL   // no lower case at all
        assertTrue(input.typesCapitals(family.now))
    }

    @Test
    fun capitalsFollowTheRunningKeyboardNotCapsLock() {
        // A keyboard whose unshifted letters are capitals now (a C64 in upper case) types them with CAPS off.
        press(1, "CAPS")
        val capitalsNow = family.now.copy(unshiftedLetters = LetterCase.CAPITALS)
        assertTrue(input.typesCapitals(capitalsNow))
        assertFalse("nothing running: the line is as written", input.typesCapitals(null))
    }

    @Test
    fun everyModifierHeldIsActiveAndCapsWhileOn() {
        press(1, "LSHIFT")
        press(2, "CTRL")
        assertEquals(setOf("LSHIFT", "CTRL", "CAPS"), input.activeKeyboardActions)
        release(1)
        press(3, "CAPS")
        assertEquals(setOf("CTRL"), input.activeKeyboardActions)
    }

    @Test
    fun capsIsOnlyOnTheIIe() {
        assertTrue(input.isSupported("CAPS"))
        family = OrbKeyboard.SMALL
        assertFalse(input.isSupported("CAPS"))
        assertTrue(input.isSupported("A"))
    }

    @Test
    fun namedKeysSendTheirCodes() {
        listOf(
            "←" to OrbKeyCodes.LEFT_ARROW,
            "→" to OrbKeyCodes.RIGHT_ARROW,
            "↑" to OrbKeyCodes.UP_ARROW,
            "↓" to OrbKeyCodes.DOWN_ARROW,
            "SPC" to OrbKeyCodes.SPACE,
            "RET" to OrbKeyCodes.RETURN,
            "ESC" to OrbKeyCodes.ESCAPE,
            "TAB" to OrbKeyCodes.TAB,
            "DEL" to OrbKeyCodes.DELETE
        ).forEachIndexed { index, (action, code) ->
            engine.inputCalls.clear()
            press(index.toLong() + 1, action)
            assertEquals(action, listOf(Call.KeyDown(index.toLong() + 1, code)), engine.inputCalls)
        }
    }

    @Test
    fun keyMissingOnThisModelIsIgnored() {
        // The Mark I has no up arrow.
        family = OrbKeyboard.SMALL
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

    // --- The DIAL ---------------------------------------------------------

    @Test
    fun onAMachineWhosePaddlesAreItsStickTheDialIsPaddleZeroAndItsFireButtonZero() {
        input.setDial(0f, firing = false)
        input.setDial(1f, firing = true)
        input.setDial(0.5f, firing = false)
        assertEquals(
            "the turn is the stick's left and right, PADDLE FIRE its button 0",
            listOf(
                FakeInputEngine.Call.PaddleAxes(-1f, 0f),
                FakeInputEngine.Call.PaddleAxes(1f, 0f),
                FakeInputEngine.Call.PaddleButtons(0b01),
                FakeInputEngine.Call.PaddleAxes(0f, 0f),
                FakeInputEngine.Call.PaddleButtons(0)
            ),
            engine.inputCalls
        )
        assertEquals("the dial doesn't buzz through the stick: it has its own feel", 0, buzzes)
    }

    @Test
    fun aDialTurnedStaysWhereItIsWhenTheStickLetsGo() {
        input.setDial(0.25f, firing = false)
        input.setPaddleAxesSource("stick", 0.3f, 0.6f, haptic = false)
        input.releasePaddleAxesSource("stick")
        assertEquals(FakeInputEngine.Call.PaddleAxes(-0.5f, 0f), engine.inputCalls.last())
    }

    @Test
    fun aMachineWithPaddlesOfItsOwnGetsTheDialThere() {
        val withPaddles = FakeInputEngine(hasDial = true)
        KeyInputHandler(withPaddles, { family }, ticker = ticker).setDial(0.75f, firing = true)
        assertEquals(listOf(FakeInputEngine.Call.Dial(0.75f, true)), withPaddles.inputCalls)
    }

    // --- Fire buttons and machine buttons ---------------------------------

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
    fun aTurboFireButtonPulsesTheFireWhileHeld() {
        input.setPaddleButtonMaskSource(1, "turbo", true, turbo = Turbo(10))
        ticker.advance(100)
        input.setPaddleButtonMaskSource(1, "turbo", false)
        assertEquals(
            listOf(Call.PaddleButtons(1), Call.PaddleButtons(0), Call.PaddleButtons(1), Call.PaddleButtons(0)),
            engine.inputCalls
        )
        assertEquals("the press buzzes once", 1, buzzes)
        ticker.advance(1_000)
        assertEquals("let go: no more pulses", 4, engine.inputCalls.size)
    }

    @Test
    fun aPlainFireButtonHeldWithATurboOneKeepsTheFireDown() {
        input.setPaddleButtonMaskSource(1, "turbo", true, turbo = Turbo(10))
        input.setPaddleButtonMaskSource(1, "plain", true)
        ticker.advance(200)
        assertEquals("the plain one holds it", listOf(Call.PaddleButtons(1)), engine.inputCalls)
    }

    @Test
    fun cancellingStopsATurboButton() {
        input.setPaddleButtonMaskSource(1, "turbo", true, turbo = Turbo(10))
        input.cancelAll()
        engine.inputCalls.clear()
        ticker.advance(1_000)
        assertEquals(emptyList<Call>(), engine.inputCalls)
    }

    @Test
    fun bothFireButtonsCanBeHeldAtOnce() {
        input.setPaddleButtonMaskSource(0b11, "b0+b1", true)
        assertEquals(listOf(Call.PaddleButtons(0b11)), engine.inputCalls)
    }

    @Test
    fun aKeyComesUpAsItWentDownWhenTheKeyboardChangedMeanwhile() {
        // The Mark I has no A* and no TAB: their releases still undo the Mark III's presses.
        press(1, "ORB_A")
        press(2, "TAB")
        family = OrbKeyboard.SMALL
        release(1)
        release(2)
        assertEquals(
            listOf(Call.MachineButtons(0b01), Call.KeyDown(2, OrbKeyCodes.TAB), Call.MachineButtons(0), Call.KeyUp(2)),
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
    fun machineButtonsAreKeysNotFireButtons() {
        // The engine decides what they are (the Apple IIe's are fire buttons, the
        // IIgs's Command and Option). A fire button held meanwhile stays apart.
        press(1, "ORB_A")
        input.setPaddleButtonMaskSource(1, "b0-button", true)
        press(2, "ORB_B")
        release(1)
        assertEquals(
            listOf(
                Call.MachineButtons(0b01),
                Call.PaddleButtons(1),
                Call.MachineButtons(0b11),
                Call.MachineButtons(0b10)
            ),
            engine.inputCalls
        )
    }

    // --- RESET -------------------------------------------------------------

    @Test
    fun resetAloneIsJustTheResetKey() {
        press(1, "RESET")
        assertEquals(listOf(Call.KeyDown(1, OrbKeyCodes.RESET)), engine.inputCalls)
    }

    @Test
    fun ctrlAndResetIsACtrlReset() {
        press(1, "CTRL")
        press(2, "RESET")
        assertEquals(Call.KeyDown(2, OrbKeyCodes.CTRL_RESET), engine.inputCalls.last())
    }

    @Test
    fun ctrlPrintScreenIsACtrlResetAndPrintScreenAloneIsAndroids() {
        val printScreen = android.view.KeyEvent.KEYCODE_SYSRQ
        assertFalse(input.physicalKeyDown(printScreen, 0, false, false))
        assertTrue(input.physicalKeyDown(printScreen, 0, true, false))
        assertEquals(OrbKeyCodes.CTRL_RESET, (engine.inputCalls.single() as Call.KeyDown).code)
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
    fun altHoldsAMachineButtonAlongsideTouch() {
        input.physicalKeyDown(android.view.KeyEvent.KEYCODE_ALT_LEFT, 0, false, false)
        press(1, "ORB_A")
        input.physicalKeyUp(android.view.KeyEvent.KEYCODE_ALT_LEFT)
        assertEquals(listOf(Call.MachineButtons(1)), engine.inputCalls)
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
        press(3, "ORB_A")
        input.setPaddleButtonMaskSource(2, "b1", true)
        input.setPaddleButtonMaskSource(2, "b1", false)
        assertEquals(4, buzzes)
    }

    @Test
    fun keysThatDoNothingDontBuzz() {
        press(1, "NONE")
        family = OrbKeyboard.SMALL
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

    // --- Locking keys ------------------------------------------------------

    @Test
    fun aLockingKeyStaysDownWhenLetGoAndComesUpWhenPressedAgain() {
        family = OrbKeyboard.SMALL
        press(1, "SHIFT_LOCK")
        release(1)
        val down = engine.inputCalls.single() as Call.KeyDown
        assertEquals("the latch holds it down", listOf(Call.KeyDown(down.token, 0x106)), engine.inputCalls)
        assertTrue("lit while down", "SHIFT_LOCK" in input.activeKeyboardActions)

        engine.inputCalls.clear()
        press(2, "SHIFT_LOCK")
        release(2)
        assertEquals(listOf(Call.KeyUp(down.token)), engine.inputCalls)
        assertFalse("SHIFT_LOCK" in input.activeKeyboardActions)
    }

    @Test
    fun aPhysicalKeyPressesTheSameLatchAsTheScreensKey() {
        family = OrbKeyboard.SMALL
        press(1, "SHIFT_LOCK")
        val down = engine.inputCalls.single() as Call.KeyDown
        engine.inputCalls.clear()
        assertTrue(input.physicalKeyDown(android.view.KeyEvent.KEYCODE_INSERT, 0, ctrl = false, isRepeat = false))
        assertTrue(input.physicalKeyUp(android.view.KeyEvent.KEYCODE_INSERT))
        assertEquals("the screen's latch, let up", listOf(Call.KeyUp(down.token)), engine.inputCalls)
        assertFalse("SHIFT_LOCK" in input.activeKeyboardActions)
    }

    @Test
    fun aNewMachineHasItsLockingKeysUp() {
        family = OrbKeyboard.SMALL
        press(1, "SHIFT_LOCK")
        input.machineStarted()
        engine.inputCalls.clear()
        assertFalse(input.activeKeyboardActions.contains("SHIFT_LOCK"))
        press(2, "SHIFT_LOCK")
        assertTrue("pressed, it goes down", engine.inputCalls.single() is Call.KeyDown)
    }

    @Test
    fun cancelLetsGoOfALockingKey() {
        family = OrbKeyboard.SMALL
        press(1, "SHIFT_LOCK")
        val down = engine.inputCalls.single() as Call.KeyDown
        engine.inputCalls.clear()
        input.cancelAll()
        assertEquals(Call.KeyUp(down.token), engine.inputCalls.first())
        assertFalse("SHIFT_LOCK" in input.activeKeyboardActions)
    }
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
                Call.MachineButtons(0)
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

    // --- A digital joystick (no analogue one) -------------------------------

    private var port: Int? = 0
    private val digitalEngine = FakeInputEngine(hasAnalogueJoystick = false)
    /** The Orb's keyboard on a machine whose joystick is eight switches. */
    private val digitalKeyboard = object : KeyboardLayout by OrbKeyboard.FULL {
        override val joystick = JoystickKind.DIGITAL
    }
    private val digital = KeyInputHandler(digitalEngine, { digitalKeyboard }, touchHaptic = { buzzes++ }, stickPort = { port }, ticker = ticker)

    @Test
    fun theMachinesJoystickKindDecidesHowTheStickWorksAsItsDrawn() {
        val declaredDigital = KeyInputHandler(engine, { digitalKeyboard }, ticker = ticker)
        assertEquals(
            "drawn eight-way, so it works eight-way: never put on the analogue joystick",
            StickMove.Holds(JoystickState.RIGHT),
            declaredDigital.setPaddleAxesSource("touch:stick", 1f, 0f)
        )
        assertEquals("an engine offering both gets the digital one", listOf(Call.Joystick(0, JoystickState.RIGHT)), engine.inputCalls)
    }

    /** [degrees] round from right, y down the screen: -35 is 35° up from right. */
    private fun KeyInputHandler.pushAt(degrees: Double, source: String = "touch:stick") =
        Math.toRadians(degrees).let { setPaddleAxesSource(source, kotlin.math.cos(it).toFloat(), kotlin.math.sin(it).toFloat()) }

    @Test
    fun aThumbDriftingUpWhileWalkingRightKeepsWalking() {
        digital.pushAt(0.0)
        assertEquals("35° up, past right's edge: still right", StickMove.Holds(JoystickState.RIGHT), digital.pushAt(-35.0))
        assertEquals(StickMove.Holds(JoystickState.UP + JoystickState.RIGHT), digital.pushAt(-45.0))
        assertEquals(
            listOf(Call.Joystick(0, JoystickState.RIGHT), Call.Joystick(0, JoystickState.UP + JoystickState.RIGHT)),
            digitalEngine.inputCalls
        )
    }

    @Test
    fun eachStickKeepsItsOwnDirection() {
        digital.pushAt(0.0)
        assertEquals("a second stick at 35° up has held nothing to keep", StickMove.Holds(JoystickState.UP + JoystickState.RIGHT), digital.pushAt(-35.0, "pad:1"))
        digital.releasePaddleAxesSource("pad:1")
        assertEquals("the touch stick takes over, still right", Call.Joystick(0, JoystickState.RIGHT), digitalEngine.inputCalls.last())
    }

    @Test
    fun theStickBuzzesAsEachNewDirectionClosesNotAsItWobbles() {
        digital.pushAt(0.0)
        digital.pushAt(-20.0)
        digital.pushAt(-45.0)
        digital.setPaddleAxesSource("touch:stick", 0f, 0f)
        assertEquals("right, then up and right; none for the wobble or the centre", 2, buzzes)
    }

    @Test
    fun anAnalogueStickIsDrawnWhereItsPut() {
        assertEquals(StickMove.AsPut, input.setPaddleAxesSource("touch:stick", 0.5f, -0.2f))
    }

    @Test
    fun theStickIsEightWaysAndAnyFireButtonIsFire() {
        digital.setPaddleAxesSource("touch:stick", 0.7f, -0.7f)
        digital.setPaddleButtonMaskSource(2, "b1", true)
        digital.setPaddleAxesSource("touch:stick", 0.71f, -0.69f)  // the same way: nothing new
        digital.releasePaddleAxesSource("touch:stick")
        digital.setPaddleButtonMaskSource(2, "b1", false)
        assertEquals(
            listOf(
                Call.Joystick(0, JoystickState.UP + JoystickState.RIGHT),
                Call.Joystick(0, JoystickState.UP + JoystickState.RIGHT + JoystickState.FIRE),
                Call.Joystick(0, JoystickState.FIRE),
                Call.Joystick(0, JoystickState.NONE)
            ),
            digitalEngine.inputCalls
        )
    }

    @Test
    fun theStickDrivesThePortInUseAndLetsGoOfTheOneItLeft() {
        port = 1
        digital.setPaddleAxesSource("touch:stick", 1f, 0f)
        port = 0
        digital.setPaddleAxesSource("touch:stick", 0f, 1f)
        assertEquals(
            listOf(
                Call.Joystick(1, JoystickState.RIGHT),
                Call.Joystick(1, JoystickState.NONE),
                Call.Joystick(0, JoystickState.DOWN)
            ),
            digitalEngine.inputCalls
        )
    }

    @Test
    fun anUnpluggedStickDrivesNothingAndLetsGoOfThePortItLeft() {
        port = 1
        digital.setPaddleAxesSource("touch:stick", 1f, 0f)
        port = null
        digital.setPaddleAxesSource("touch:stick", 0f, 1f)
        digital.setPaddleButtonMaskSource(2, "b1", true)
        assertEquals(listOf(Call.Joystick(1, JoystickState.RIGHT), Call.Joystick(1, JoystickState.NONE)), digitalEngine.inputCalls)
    }

    @Test
    fun afterCancelTheDigitalStickStartsAfresh() {
        digital.setPaddleAxesSource("touch:stick", 1f, 0f)
        digital.cancelAll()
        digitalEngine.inputCalls.clear()
        digital.setPaddleAxesSource("touch:stick", 1f, 0f)
        assertEquals(listOf(Call.Joystick(0, JoystickState.RIGHT)), digitalEngine.inputCalls)
    }

    /** A keyboard whose CAPS is the machine's own key, not the app's CAPS LOCK (the Amiga's). */
    private val ownCaps = object : KeyboardLayout by OrbKeyboard.FULL {
        override val actions = KeyActions(
            KeyActionRegistry.SHARED.filter { it.action != "CAPS" } + KeyActionMetadata("CAPS", KeyActionCategory.SYSTEM, KeyActionBehavior.Key)
        )
        override fun encode(action: String, modifiers: Modifiers): Int? =
            if (action == "CAPS") OWN_CAPS_CODE else OrbKeyboard.FULL.encode(action, modifiers)
    }
    private val OWN_CAPS_CODE = 0x62

    @Test
    fun aKeyboardWhoseCapsIsItsOwnKeyNeitherLightsItNorTypesCapitalsForTheAppsCapsLock() {
        val input = KeyInputHandler(engine, { ownCaps }, touchHaptic = {}, ticker = ticker)
        assertTrue("the app's CAPS LOCK starts on", input.capsLockActive)
        assertFalse("the machine's own CAPS isn't lit by it", "CAPS" in input.activeKeyboardActions)
        assertFalse("nor are letters typed for you in capitals", input.typesCapitals(OrbKeyboard.FULL.now))
        input.pressKey(1, key("CAPS"))
        assertEquals("pressed, it goes to the machine as a key", listOf(Call.KeyDown(1, OWN_CAPS_CODE)), engine.inputCalls)
    }
}

