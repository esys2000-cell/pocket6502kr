package com.pocket6502.check

import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.controls.ControllerInput
import com.rainbowdev.pocket.ui.AppSettings
import com.rainbowdev.pocket.ui.ControllerEvents
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Moving through the app with a controller (CONTROLLER_MENUS_DESIGN.md): the
 * d-pad's focus, START + SELECT's bar, B. Arrows and Back go in as Android's
 * keys, as a controller's d-pad and B reach a screen that isn't the game;
 * START + SELECT where the app takes a controller's buttons.
 */
@RunWith(AndroidJUnit4::class)
class ControllerCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** The library, opened by touch: the d-pad's first press puts the focus on it, not on the toolbar behind it. */
    @Test
    fun theLibraryTakesTheDpadsFocus() = app.check {
        launch { standInAsked() }
        openLibrary()
        pressKey(KeyEvent.KEYCODE_DPAD_DOWN)
        val first = focusedNow() ?: throw TourError("nothing has the focus after a d-pad press (on screen: ${textsOnScreen()})")
        if (first in TOOLBAR) throw TourError("the focus is on the toolbar's \"$first\", behind the library")
        pressKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        val next = focusedNow() ?: throw TourError("the focus went from \"$first\" to nothing")
        if (next == first) throw TourError("the d-pad didn't move the focus from \"$first\"")
        if (next in TOOLBAR) throw TourError("the focus went from \"$first\" to the toolbar's \"$next\", behind the library")
    }

    /**
     * START + SELECT on the game screen: the bar has the focus on SYS, the
     * game paused; ▶ walks it, A opens a menu, ▶ in a menu opens the next,
     * Back closes it onto its button, Back again gives the game back.
     */
    @Test
    fun startAndSelectFocusTheBar() = app.check {
        startIIe { standInAsked() }
        pressStartAndSelect()
        waitUntil("SYS framed", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "System" }
        waitUntil("the game paused for the bar") { onEmulator { !it.acceptsGameKeys() } }
        pressKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        waitUntil("SAVES framed", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "Save, load and set picture" }
        pressKey(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor("★ SAVE")
        pressKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        waitFor("SPLIT")
        back()
        waitUntil("INPUT framed after its menu closed", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "Input" }
        back()
        waitUntil("the game going again") { onEmulator { it.acceptsGameKeys() } }
        waitUntil("no frame left on the bar", seen = { "focus on ${focusedNow()}" }) { focusedNow() !in TOOLBAR }
    }

    /** The bar remembers where the d-pad left it: B on VIEW, then START + SELECT, and VIEW is framed again, not SYS. */
    @Test
    fun theBarComesBackWhereItWasLeft() = app.check {
        startIIe { standInAsked() }
        pressStartAndSelect()
        waitUntil("SYS framed", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "System" }
        repeat(4) { pressKey(KeyEvent.KEYCODE_DPAD_RIGHT) }
        waitUntil("VIEW framed", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "View" }
        back()
        waitUntil("the game going again") { onEmulator { it.acceptsGameKeys() } }
        pressStartAndSelect()
        waitUntil("VIEW framed again", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "View" }
        // A touch (here: the bar's own VIEW menu, opened and closed by touch) drops the focus; the bar still remembers.
        back()
        waitUntil("the game going again") { onEmulator { it.acceptsGameKeys() } }
        tapDesc("View")
        back()
        pressStartAndSelect()
        waitUntil("VIEW framed after a touch", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "View" }
    }

    /** After a touch, one START + SELECT frames SYS: it asks for d-pad mode itself (its keys go to the game, not to Compose). */
    @Test
    fun afterATouchOneStartAndSelectFramesSys() = app.check {
        startIIe { standInAsked() }
        tapDesc("View")
        back()
        pressStartAndSelect()
        waitUntil("SYS framed at the first START + SELECT", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "System" }
    }

    /** A choice in a menu leaves the bar: the game goes on, and no frame is left on it. */
    @Test
    fun aChoiceLeavesTheBarWithoutAFrame() = app.check {
        startIIe { standInAsked() }
        pressStartAndSelect()
        waitUntil("SYS framed", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "System" }
        pressKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        waitUntil("INPUT framed", seen = { "focus on ${focusedNow()}" }) { focusedNow() == "Input" }
        pressKey(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor("SPLIT")
        // ▼ then A: SPLIT or FULL, whichever the menu put the focus on first. Either is a choice.
        pressKey(KeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(KeyEvent.KEYCODE_DPAD_CENTER)
        waitUntil("the game going again") { onEmulator { it.acceptsGameKeys() } }
        waitUntil("no frame left on the bar", seen = { "focus on ${focusedNow()}" }) { focusedNow() !in TOOLBAR }
    }

    /** The check's own controller counts as asked about already: no "use it?" over the checks (as a real one, once answered). */
    private fun AppSettings.standInAsked() {
        controls.controllersAsked = setOf(ControllerInput.identity(name = null, descriptor = null))
    }

    /** START and SELECT held together on the check's own controller, as the app takes a real one's. */
    private fun TourDriver.pressStartAndSelect() {
        val start = KeyEvent.KEYCODE_BUTTON_START
        val select = KeyEvent.KEYCODE_BUTTON_SELECT
        onEmulator {
            it.controllerInput.keyDown(CHECK_DEVICE, start, ControllerEvents.padKey(start)!!, gameScreen = it.acceptsGameKeys())
            it.controllerInput.keyDown(CHECK_DEVICE, select, ControllerEvents.padKey(select)!!, gameScreen = it.acceptsGameKeys())
        }
        settle(KEY_MS)
        onEmulator {
            it.controllerInput.keyUp(CHECK_DEVICE, start)
            it.controllerInput.keyUp(CHECK_DEVICE, select)
        }
    }

    private companion object {
        /** The toolbar's buttons, by description: where the focus mustn't be while the library is up. */
        val TOOLBAR = setOf("System", "Save, load and set picture", "Game library", "Input", "View", "Help")
        /** No real device: the check's own controller. */
        const val CHECK_DEVICE = -1
    }
}
