package com.pocket6502.check

import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocket6502.core.InputMode
import com.pocket6502.core.InputSelection
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.pocket6502.ui.ControllerEvents
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * INPUT's ways to play, on the phone (tools/check.bat app): each chosen from
 * the menu, then used to type at BASIC's prompt on [PromptDisk]; and the
 * keyboard button by the drives. FULL is [AppCheck]'s. check.bat backs up
 * the app's data first and puts it back after, as for [AppCheck].
 */
@RunWith(AndroidJUnit4::class)
class InputCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** INPUT → SPLIT: its letters, the 123 layer and RETURN type a line BASIC runs. */
    @Test
    fun splitTypesALineBasicRuns() = with(app.tour) {
        startIIe { inputSelection = InputSelection.FIRST_LAUNCH.chooseFull() }
        chooseInput("SPLIT", InputMode.SPLIT)
        "PRINT".forEach { tap(it.toString(), settleMs = KEY_MS) }
        tap(DIGITS_LAYER)
        "21".forEach { tap(it.toString(), settleMs = KEY_MS) }
        tap("RETURN")
        waitForAppleLine("21", ANSWER_MS)
    }

    /** INPUT → WORDS: letters and digits go into its line, and RETURN sends the line. */
    @Test
    fun wordsSendsTheLineTyped() = with(app.tour) {
        startIIe()
        chooseInput("WORDS", InputMode.WORDS)
        "PRINT".forEach { tap(it.toString(), settleMs = KEY_MS) }
        tap(DIGITS_LAYER)
        "42".forEach { tap(it.toString(), settleMs = KEY_MS) }
        tap("RETURN")
        waitForAppleLine("42", ANSWER_MS)
    }

    /** INPUT → TOUCHSCREEN: the active profile's keys (The Bard's Tale's digits) type on the Apple. */
    @Test
    fun touchscreenTypesWithTheProfilesKeys() = with(app.tour) {
        startIIe { setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIE, TOUCH_PROFILE) }
        chooseInput("TOUCHSCREEN", InputMode.TOUCHSCREEN)
        "12".forEach { tap(it.toString(), settleMs = KEY_MS) }
        waitForAppleLine("${PromptDisk.PROMPT}12", ANSWER_MS)
    }

    /**
     * INPUT → CONTROLLER: the Gamepad profile's START is RETURN. A real
     * controller can't be plugged in, so START goes in where the app takes
     * a controller's buttons (MainActivity hands them on there).
     */
    @Test
    fun controllerStartIsReturn() = with(app.tour) {
        startIIe { setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIE, CONTROLLER_PROFILE) }
        chooseInput("CONTROLLER", InputMode.CONTROLLER)
        typeOnHardwareKeyboard("PRINT 31")
        pressOnController(KeyEvent.KEYCODE_BUTTON_START)
        waitForAppleLine("31", ANSWER_MS)
    }

    /**
     * The keyboard button: from SPLIT it pulls FULL down and goes back; in a
     * FULL chosen in INPUT it hides and shows the keys.
     */
    @Test
    fun theKeyboardButtonPullsFullDownAndHidesIt() = with(app.tour) {
        startIIe()
        tapDesc("Open the full keyboard")
        waitForInput("FULL pulled down from SPLIT") { it.keysShowing && it.returnMode == InputMode.SPLIT }
        tapDesc("Close the keyboard")
        waitForInput("back in SPLIT") { it.mode == InputMode.SPLIT && !it.pulledDown }
        chooseInput("FULL", InputMode.FULL_KEYBOARD)
        tapDesc("Hide the keyboard")
        waitForInput("FULL's keys hidden") { it.mode == InputMode.FULL_KEYBOARD && it.keysHidden }
        tapDesc("Show the keyboard")
        waitForInput("FULL's keys showing") { it.keysShowing }
    }

    // --- Steps ---

    /** INPUT → [row]: [mode] is chosen (and kept for the next start). */
    private fun TourDriver.chooseInput(row: String, mode: InputMode) {
        tap("INPUT")
        tap(row)
        waitForInput("INPUT → $row") { it.mode == mode }
    }

    /** The input chosen satisfies [ready]: as the app keeps it, which follows what's on screen. */
    private fun TourDriver.waitForInput(what: String, ready: (InputSelection) -> Boolean) {
        val deadline = System.currentTimeMillis() + STATE_MS
        while (!ready(prefs.inputSelection)) {
            if (System.currentTimeMillis() >= deadline) throw TourError("not $what within ${STATE_MS / 1000} s")
            settle(POLL_MS)
        }
    }

    /** A controller's button [keyCode] pressed and let go, as MainActivity passes it on. */
    private fun TourDriver.pressOnController(keyCode: Int) {
        val key = ControllerEvents.padKey(keyCode) ?: throw TourError("$keyCode isn't a controller button")
        onEmulator { it.controllerInput.keyDown(CHECK_DEVICE, keyCode, key, gameScreen = it.acceptsGameKeys()) }
        settle(KEY_MS)
        onEmulator { it.controllerInput.keyUp(CHECK_DEVICE, keyCode) }
    }

    private companion object {
        /** The strips' layer key on the letters: it goes to the digits. */
        const val DIGITS_LAYER = "123"
        /** A built-in profile with keys 1 to 6 on the strips. */
        const val TOUCH_PROFILE = "game-bards-tale"
        /** The built-in Gamepad profile: START is RETURN. */
        const val CONTROLLER_PROFILE = "game-controller"
        /** No real device: the check's own controller. */
        const val CHECK_DEVICE = -1
    }
}
