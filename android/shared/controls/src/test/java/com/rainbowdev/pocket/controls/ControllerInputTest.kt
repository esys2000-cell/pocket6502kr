package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.OrbKeyCodes
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.input.FakeInputEngine
import com.rainbowdev.pocket.input.FakeInputEngine.Call
import com.rainbowdev.pocket.input.KeyInputHandler
import com.rainbowdev.pocket.input.ManualTicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules for game controllers (CONTROLLER_INPUT_DESIGN.md, edge cases). */
class ControllerInputTest {
    private val engine = FakeInputEngine()
    private var family = OrbKeyboard.FULL
    private var buzzes = 0
    private val keys = KeyInputHandler(engine, { family }, touchHaptic = { buzzes++ }, ticker = ManualTicker())
    private val pad = ControllerInput(keys)

    private val defaultMap get() = ControllerMap.default(family)

    // Android key codes are just IDs here; any distinct numbers do.
    private val codeA = 96
    private val codeB = 97
    private val codeStart = 108
    private val codeSelect = 109
    private val codeL2 = 104
    private val codeUp = 19
    private val codeRight = 22

    private fun down(code: Int, key: PadKey, device: Int = 1, gameScreen: Boolean = true) =
        pad.keyDown(device, code, key, gameScreen)

    private fun up(code: Int, device: Int = 1) = pad.keyUp(device, code)

    private val a = PadKey.Button(PadButton.A)
    private val b = PadKey.Button(PadButton.B)
    private val start = PadKey.Button(PadButton.START)
    private val select = PadKey.Button(PadButton.SELECT)
    private val l2 = PadKey.Button(PadButton.L2)
    private val dpadUp = PadKey.Dpad(DpadDirection.UP)
    private val dpadRight = PadKey.Dpad(DpadDirection.RIGHT)

    private fun keyDowns() = engine.inputCalls.filterIsInstance<Call.KeyDown>()
    private fun keyUps() = engine.inputCalls.filterIsInstance<Call.KeyUp>()
    private fun lastButtons() = engine.inputCalls.filterIsInstance<Call.PaddleButtons>().lastOrNull()?.mask
    private fun lastAxes() = engine.inputCalls.filterIsInstance<Call.PaddleAxes>().lastOrNull()

    // --- The default map ----------------------------------------------------

    @Test
    fun defaultMapFiresAndSendsReturn() {
        pad.setMap(defaultMap)
        down(codeA, a)
        assertEquals(1, lastButtons())
        up(codeA)
        assertEquals(0, lastButtons())
        down(codeStart, start)
        assertEquals(OrbKeyCodes.RETURN, keyDowns().single().code)
        up(codeStart)
        assertEquals(keyDowns().single().token, keyUps().single().token)
    }

    @Test
    fun controllerNeverBuzzesThePhone() {
        pad.setMap(defaultMap)
        down(codeA, a)
        down(codeStart, start)
        pad.motion(1, PadAxes(leftX = 1f), gameScreen = true)
        assertEquals(0, buzzes)
    }

    @Test
    fun aKeyboardWithoutUpArrowsDpadHasNoUpKey() {
        family = OrbKeyboard.SMALL
        pad.setMap(defaultMap)
        down(codeUp, dpadUp)
        assertTrue(keyDowns().isEmpty())
        down(codeRight, dpadRight) // now north-east: nothing assigned either
        assertTrue(keyDowns().isEmpty())
        up(codeUp) // east only
        assertEquals(OrbKeyCodes.RIGHT_ARROW, keyDowns().single().code)
    }

    /** A digital joystick's D-pad and stick both drive it (the Atari's default): whichever is pushed moves it. */
    @Test
    fun aDigitalJoystickMovesWithTheDpadOrTheStick() {
        pad.setMap(ControllerMap(dpad = PadDirectionalMap.JOYSTICK, leftStick = PadDirectionalMap.JOYSTICK))
        down(codeRight, dpadRight)
        assertEquals(Call.PaddleAxes(1f, 0f), lastAxes())
        up(codeRight)
        assertEquals("let go: centred", Call.PaddleAxes(0f, 0f), lastAxes())
        pad.motion(1, PadAxes(leftX = -1f), gameScreen = true)
        assertTrue("the stick pushes it left", checkNotNull(lastAxes()).x < 0f)
        down(codeUp, dpadUp)
        assertEquals("the D-pad, pushed too, comes first", Call.PaddleAxes(0f, -1f), lastAxes())
    }

    // --- Off: FULL, SPLIT, pulled-down keyboard ---------------------------

    @Test
    fun offTheButtonsAreTakenButDoNothing() {
        pad.setMap(null)
        assertTrue(down(codeB, b)) // taken: B must not become Back
        assertTrue(up(codeB))
        assertTrue(engine.inputCalls.isEmpty())
    }

    // --- START + SELECT: the menus ---------------------------------------------

    @Test
    fun startAndSelectTogetherOpenTheMenusAndTheGameLetsGoOfBoth() {
        pad.setMap(defaultMap)
        down(codeStart, start)
        assertEquals("START reaches the game first, as RETURN", OrbKeyCodes.RETURN, keyDowns().single().code)
        assertTrue(down(codeSelect, select))
        assertEquals("the menus are wanted", 1, pad.menuChords)
        assertEquals("the game let go of RETURN", keyDowns().map { it.token }.toSet(), keyUps().map { it.token }.toSet())
        val upsBefore = keyUps().size
        assertTrue("START's release is taken", up(codeStart))
        assertTrue("and SELECT's", up(codeSelect))
        assertEquals("nothing more reaches the game", upsBefore, keyUps().size)
    }

    @Test
    fun startOrSelectAloneIsTheGamesKey() {
        pad.setMap(defaultMap)
        down(codeStart, start)
        up(codeStart)
        down(codeSelect, select)
        up(codeSelect)
        assertEquals(0, pad.menuChords)
    }

    @Test
    fun whileTheAppHasTheControllerStartAndSelectTogetherAreStillTheChord() {
        assertTrue("taken: never Android's, which could press what's framed", down(codeStart, start, gameScreen = false))
        assertEquals("one of the two alone is nothing", 0, pad.menuChords)
        assertTrue(down(codeSelect, select, gameScreen = false))
        assertEquals("both: the chord (the bar gives the game back)", 1, pad.menuChords)
        assertTrue("their releases are taken too", up(codeStart))
        assertTrue(up(codeSelect))
    }

    @Test
    fun whileTheAppHasTheControllerALoneStartIsTakenAndDoesNothing() {
        assertTrue(down(codeStart, start, gameScreen = false))
        assertTrue(up(codeStart))
        assertTrue(down(codeStart, start, gameScreen = false))
        assertEquals("START let go in between: no chord", 0, pad.menuChords)
        assertTrue(engine.inputCalls.isEmpty())
    }

    @Test
    fun offTheGameScreenButtonsGoToAndroid() {
        pad.setMap(defaultMap)
        assertFalse(down(codeB, b, gameScreen = false))
        assertFalse(up(codeB))
        assertTrue(engine.inputCalls.isEmpty())
    }

    @Test
    fun aRepeatOfAPressAndroidHadStaysWithAndroid() {
        pad.setMap(defaultMap)
        assertFalse(down(codeB, b, gameScreen = false))
        assertFalse(pad.keyDown(1, codeB, b, gameScreen = true, isRepeat = true))
        assertTrue(engine.inputCalls.isEmpty())
    }

    @Test
    fun aPressTakenOnTheGameScreenEndsThereEvenIfAMenuOpened() {
        pad.setMap(defaultMap)
        assertTrue(down(codeStart, start))
        assertTrue(pad.keyDown(1, codeStart, start, gameScreen = false, isRepeat = true))
        assertTrue(up(codeStart))
        assertEquals(1, keyUps().size)
    }

    @Test
    fun pullingTheKeyboardDownLetsGoOfEverything() {
        pad.setMap(defaultMap)
        down(codeA, a)
        down(codeStart, start)
        pad.motion(1, PadAxes(leftX = 1f), gameScreen = true)
        pad.setMap(null) // keyboard pulled down: FULL
        assertEquals(0, lastButtons())
        assertEquals(1, keyUps().size)
        assertEquals(Call.PaddleAxes(0f, 0f), lastAxes())
    }

    @Test
    fun aButtonHeldWhileTheControllerTurnsOnPressesNothingUntilPressedAgain() {
        pad.setMap(null)
        down(codeStart, start)
        pad.setMap(defaultMap)
        assertTrue(keyDowns().isEmpty())
        up(codeStart)
        down(codeStart, start)
        assertEquals(1, keyDowns().size)
    }

    // --- Cancelled input ---------------------------------------------------

    @Test
    fun afterCancelAHeldButtonIsDeadUntilLetGo() {
        pad.setMap(defaultMap)
        down(codeStart, start)
        keys.cancelAll()
        engine.inputCalls.clear()
        assertTrue(up(codeStart)) // still taken
        assertTrue(keyUps().isEmpty()) // already let go natively
        down(codeStart, start)
        assertEquals(1, keyDowns().size)
    }

    // --- Disconnects -------------------------------------------------------

    @Test
    fun aControllerThatGoesAwayLetsGoOfEverything() {
        pad.setMap(defaultMap)
        down(codeA, a)
        down(codeStart, start)
        pad.motion(1, PadAxes(leftX = -1f), gameScreen = true)
        pad.deviceRemoved(1)
        assertEquals(0, lastButtons())
        assertEquals(1, keyUps().size)
        assertEquals(Call.PaddleAxes(0f, 0f), lastAxes())
        assertFalse(up(codeStart)) // unknown now
    }

    // --- One input reported twice ------------------------------------------

    @Test
    fun l2AsKeyAndTriggerIsOnePress() {
        pad.setMap(ControllerMap(buttons = mapOf(PadButton.L2 to PadButtonAction.Key("SPC"))))
        down(codeL2, l2)
        pad.motion(1, PadAxes(leftTrigger = 1f), gameScreen = true)
        assertEquals(1, keyDowns().size)
        up(codeL2) // the axis still holds it
        assertTrue(keyUps().isEmpty())
        pad.motion(1, PadAxes(leftTrigger = 0f), gameScreen = true)
        assertEquals(1, keyUps().size)
    }

    @Test
    fun triggerHasHysteresis() {
        pad.setMap(ControllerMap(buttons = mapOf(PadButton.R2 to PadButtonAction.Key("SPC"))))
        pad.motion(1, PadAxes(rightTrigger = 0.4f), gameScreen = true)
        assertTrue(keyDowns().isEmpty())
        pad.motion(1, PadAxes(rightTrigger = 0.6f), gameScreen = true)
        pad.motion(1, PadAxes(rightTrigger = 0.4f), gameScreen = true)
        assertEquals(1, keyDowns().size)
        assertTrue(keyUps().isEmpty())
        pad.motion(1, PadAxes(rightTrigger = 0.2f), gameScreen = true)
        assertEquals(1, keyUps().size)
    }

    @Test
    fun dpadAsKeysAndHatIsOnePress() {
        pad.setMap(defaultMap)
        down(codeUp, dpadUp)
        pad.motion(1, PadAxes(hatY = -1f), gameScreen = true)
        assertEquals(listOf(OrbKeyCodes.UP_ARROW), keyDowns().map { it.code })
        up(codeUp)
        assertTrue(keyUps().isEmpty())
        pad.motion(1, PadAxes(), gameScreen = true)
        assertEquals(1, keyUps().size)
    }

    @Test
    fun anEmptyDiagonalKeepsTheArrowHeld() {
        pad.setMap(defaultMap)
        // Up, then roll onto up + right (no key there): ↑ stays held.
        pad.motion(1, PadAxes(hatY = -1f), gameScreen = true)
        pad.motion(1, PadAxes(hatX = 1f, hatY = -1f), gameScreen = true)
        assertEquals(listOf(OrbKeyCodes.UP_ARROW), keyDowns().map { it.code })
        assertTrue(keyUps().isEmpty())
        // On to just right: ↑ lets go, → goes down.
        pad.motion(1, PadAxes(hatX = 1f), gameScreen = true)
        assertEquals(listOf(OrbKeyCodes.UP_ARROW, OrbKeyCodes.RIGHT_ARROW), keyDowns().map { it.code })
        assertEquals(1, keyUps().size)
    }

    @Test
    fun aDiagonalWithAKeyPlaysItsOwnKey() {
        pad.setMap(defaultMap.copy(dpad = defaultMap.dpad.copy(keys = defaultMap.dpad.keys + (DpadSector.NORTH_EAST to "SPC"))))
        pad.motion(1, PadAxes(hatY = -1f), gameScreen = true)
        pad.motion(1, PadAxes(hatX = 1f, hatY = -1f), gameScreen = true)
        assertEquals(listOf(OrbKeyCodes.UP_ARROW, OrbKeyCodes.SPACE), keyDowns().map { it.code })
    }

    @Test
    fun startingOnAnEmptyDiagonalPlaysNothing() {
        pad.setMap(defaultMap)
        pad.motion(1, PadAxes(hatX = 1f, hatY = -1f), gameScreen = true)
        assertTrue(keyDowns().isEmpty())
    }

    @Test
    fun twoButtonsOnTheSameFireButtonDontReleaseEachOther() {
        pad.setMap(ControllerMap(buttons = mapOf(
            PadButton.A to PadButtonAction.Fire(0),
            PadButton.X to PadButtonAction.Fire(0)
        )))
        down(codeA, a)
        down(99, PadKey.Button(PadButton.X))
        up(codeA)
        assertEquals(1, lastButtons())
        up(99)
        assertEquals(0, lastButtons())
    }

    @Test
    fun bothFireButtonsAtOnce() {
        pad.setMap(ControllerMap(buttons = mapOf(PadButton.A to PadButtonAction.Fire(2))))
        down(codeA, a)
        assertEquals(0b11, lastButtons())
    }

    @Test
    fun aFireButtonTheKeyboardHasntGotPressesNothing() {
        pad.setMap(ControllerMap(buttons = mapOf(PadButton.A to PadButtonAction.Fire(3))))
        down(codeA, a)
        assertEquals(null, lastButtons())
    }

    // --- Sticks ----------------------------------------------------------

    @Test
    fun restingStickNeverTakesTheJoystickFromTouch() {
        pad.setMap(defaultMap)
        keys.setPaddleAxesSource("touch", 0.5f, 0f, haptic = false)
        pad.motion(1, PadAxes(leftX = 0.05f), gameScreen = true)
        assertEquals(Call.PaddleAxes(0.5f, 0f), lastAxes())
    }

    @Test
    fun stickCornersAreClampedToTheCircle() {
        pad.setMap(defaultMap)
        pad.motion(1, PadAxes(leftX = 1f, leftY = 1f), gameScreen = true)
        val axes = lastAxes()!!
        assertTrue(axes.x <= 1f && axes.y <= 1f)
        assertEquals(axes.x, axes.y, 0.0001f)
        assertEquals(1f, axes.x * axes.x + axes.y * axes.y, 0.01f)
    }

    @Test
    fun dpadAsJoystickIsFullTilt() {
        pad.setMap(ControllerMap(dpad = PadDirectionalMap.JOYSTICK))
        down(codeUp, dpadUp)
        down(codeRight, dpadRight)
        assertEquals(Call.PaddleAxes(1f, -1f), lastAxes())
        up(codeUp)
        up(codeRight)
        assertEquals(Call.PaddleAxes(0f, 0f), lastAxes())
    }

    @Test
    fun stickAsKeysPressesOneDirectionAtATime() {
        pad.setMap(ControllerMap(rightStick = PadDirectionalMap(
            mode = PadDirectionalMode.KEYS,
            keys = mapOf(DpadSector.NORTH to "I", DpadSector.EAST to "L")
        )))
        pad.motion(1, PadAxes(rightY = -1f), gameScreen = true)
        assertEquals(listOf('I'.code), keyDowns().map { it.code })
        pad.motion(1, PadAxes(rightX = 1f), gameScreen = true)
        assertEquals(listOf('I'.code, 'L'.code), keyDowns().map { it.code })
        assertEquals(1, keyUps().size)
    }

    @Test
    fun stickDirectionDoesntChatterOnABorder() {
        // 30° is the edge between east and south-east (JoystickState.ofAxes);
        // a few degrees past it keeps the direction already held.
        fun at(degrees: Double, previous: DpadSector?) = Math.toRadians(degrees).let {
            ControllerSectors.stickSector(kotlin.math.cos(it).toFloat(), kotlin.math.sin(it).toFloat(), 0.15f, previous)
        }
        val east = at(0.0, null)
        assertEquals(DpadSector.EAST, east)
        assertEquals("held east, just past its edge", DpadSector.EAST, at(35.0, east))
        assertEquals("not held, past the edge", DpadSector.SOUTH_EAST, at(35.0, null))
    }

    @Test
    fun offTheGameScreenSticksCountAsLetGo() {
        pad.setMap(defaultMap)
        pad.motion(1, PadAxes(leftX = 1f), gameScreen = true)
        assertFalse(pad.motion(1, PadAxes(leftX = 1f), gameScreen = false))
        assertEquals(Call.PaddleAxes(0f, 0f), lastAxes())
    }

    // --- The editor's CONTROLLER view: pressing a real button picks it --------

    @Test
    fun whilePickingPressesSelectASlotAndDontPlay() {
        pad.setMap(defaultMap)
        val picked = mutableListOf<ControllerSlot?>()
        pad.picker = { picked += it }
        assertTrue(down(codeA, a))
        assertTrue(up(codeA))
        down(codeUp, dpadUp)
        assertEquals(listOf(ControllerSlot.A, ControllerSlot.DPAD), picked)
        assertTrue(engine.inputCalls.isEmpty())
    }

    @Test
    fun aStickOrTriggerPicksOncePerPush() {
        val picked = mutableListOf<ControllerSlot?>()
        pad.picker = { picked += it }
        pad.motion(1, PadAxes(rightX = 0.8f), gameScreen = false)
        pad.motion(1, PadAxes(rightX = 1f), gameScreen = false)
        pad.motion(1, PadAxes(), gameScreen = false)
        pad.motion(1, PadAxes(leftTrigger = 1f), gameScreen = false)
        assertEquals(listOf(ControllerSlot.RIGHT_STICK, ControllerSlot.L2), picked)
    }

    @Test
    fun anExtraButtonSaysItCantBeSet() {
        val picked = mutableListOf<ControllerSlot?>()
        pad.picker = { picked += it }
        assertTrue(pad.unknownButton(1, 200, down = true))
        assertTrue(pad.unknownButton(1, 200, down = false))
        assertEquals(listOf<ControllerSlot?>(null), picked)
        pad.picker = null
        assertFalse(pad.unknownButton(1, 200, down = false))
    }

    @Test
    fun aButtonPressedWhilePickingEndsQuietlyAfterTheViewCloses() {
        pad.setMap(defaultMap)
        pad.picker = {}
        down(codeStart, start)
        pad.picker = null
        assertTrue(up(codeStart))
        assertTrue(engine.inputCalls.isEmpty())
    }

    @Test
    fun connectedFollowsDevices() {
        pad.deviceAdded(1)
        pad.deviceAdded(2)
        assertEquals(listOf(1, 2), pad.connected.map { it.id })
        pad.deviceRemoved(1)
        assertEquals(listOf(2), pad.connected.map { it.id })
    }

    // --- Several controllers -----------------------------------------------

    @Test
    fun onlyTheFirstControllerDrivesTheJoystick() {
        pad.setMap(defaultMap)
        pad.deviceAdded(1)
        pad.deviceAdded(2)
        pad.motion(2, PadAxes(leftX = 1f), gameScreen = true)
        assertEquals(null, lastAxes())
        // Its fire buttons still work.
        down(codeA, a, device = 2)
        assertEquals(1, lastButtons())
    }

    @Test
    fun whenTheFirstControllerGoesTheNextDrivesTheJoystick() {
        pad.setMap(defaultMap)
        pad.deviceAdded(1)
        pad.motion(2, PadAxes(leftX = -1f), gameScreen = true)
        pad.deviceRemoved(1)
        assertEquals(-1f, lastAxes()!!.x, 0.0001f)
    }
}
