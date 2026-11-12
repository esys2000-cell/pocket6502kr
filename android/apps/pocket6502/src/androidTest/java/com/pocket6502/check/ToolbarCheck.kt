package com.pocket6502.check

import android.graphics.Bitmap
import android.graphics.Point
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.input.TouchHaptics
import com.rainbowdev.pocket.ui.ShaderCatalog
import com.rainbowdev.pocket.ui.VIEWPORT_LOCK
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The toolbar's menus the other checks don't drive, on the phone
 * (tools/check.bat app): SYS → POWER OFF, INPUT → HAPTICS, VIEW → SHADER
 * and VIEWPORT, HELP → HINTS and ABOUT. Like [AppCheck], each starts the
 * app afresh and needs no game from the library.
 */
@RunWith(AndroidJUnit4::class)
class ToolbarCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** SYS → POWER OFF stops the machine; SYS → RESET starts it again from its disk. */
    @Test
    fun powerOffStopsTheMachineAndResetStartsIt() = app.check {
        startIIe()
        systemMenu("POWER OFF")
        waitForState("the machine off") { !it.machine.emuRunning }
        systemMenu("RESET")
        waitForState("the machine on again", BOOT_MS) { it.machine.emuRunning }
        waitForScreenLine(PromptDisk.PROMPT, BOOT_MS)
    }

    /** INPUT → HAPTICS: switched on, its sliders set the strength and length kept; switched off again. */
    @Test
    fun hapticsSwitchOnAndTheirSlidersSetStrengthAndLength() = app.check {
        launch()
        tap("INPUT")
        tap("HAPTICS")
        assumeFalse("this phone can't vibrate", has(CANT_VIBRATE, timeoutMs = 0))
        tap("HAPTICS")
        waitForState("haptics on") { it.haptics.enabled }
        waitUntil("haptics on kept") { settings.haptics.enabled }
        val sliders = findAllNow(By.clazz(SLIDER)).sortedBy { it.visibleBounds.top }
        if (sliders.size != 2) throw TourError("HAPTICS has ${sliders.size} sliders, not STRENGTH and LENGTH")
        if (state().haptics.strengthAdjustable) {
            sliderFollows("STRENGTH", sliders[0]) { it.haptics.strengthPercent }
            waitUntil("STRENGTH kept") { settings.haptics.strengthPercent == state().haptics.strengthPercent }
        }
        sliderFollows("LENGTH", sliders[1], minTravel = LENGTH_TRAVEL_MS) { it.haptics.lengthMs }
        waitUntil("LENGTH kept") { settings.haptics.lengthMs == state().haptics.lengthMs }
        tap("HAPTICS")
        waitForState("haptics off") { !it.haptics.enabled }
        waitUntil("haptics off kept") { !settings.haptics.enabled }
    }

    /**
     * VIEW → SHADER: a shader with settings turns on, changes the picture
     * (the screen is compared with the shader off), and its settings follow
     * their sliders and RESET TO DEFAULTS; OFF turns it off.
     */
    @Test
    fun aShaderChangesThePictureAndItsSettingsFollowTheirSliders() = app.check {
        startIIe()
        fillScreen()
        val off = screen()
        settle(CURSOR_BLINK_MS)
        val byItself = changedPixels(off, screen())
        val shader = ShaderCatalog.FULL_CRT
        tap("VIEW")
        tap("SHADER")
        tap(shader.label)
        waitForState("${shader.label} on") { it.shader.spec == shader }
        waitUntil("${shader.label} kept") { settings.view.videoShaderId == shader.id }
        val sliders = findAllNow(By.clazz(SLIDER)).sortedBy { it.visibleBounds.top }
        if (sliders.size != shader.settings.size) {
            throw TourError("${shader.label} has ${sliders.size} sliders, not ${shader.settings.size}")
        }
        shader.settings.zip(sliders).forEach { (setting, slider) ->
            val key = ShaderCatalog.settingKey(shader, setting)
            sliderFollows(setting.label, slider) { it.shader.settingPercents[key] ?: setting.defaultPercent }
        }
        tap("RESET TO DEFAULTS")
        waitForState("${shader.label}'s settings back to their defaults") { now ->
            shader.settings.all { now.shader.settingPercents[ShaderCatalog.settingKey(shader, it)] == it.defaultPercent }
        }
        back()
        val changed = changedPixels(off, screen())
        if (changed < maxOf(byItself * SHADER_OVER_BLINK, SHADER_MIN_CHANGED)) {
            throw TourError("${shader.label} changed ${percent(changed)} of the screen; it changes ${percent(byItself)} by itself")
        }
        tap("VIEW")
        tap("SHADER")
        tap(ShaderCatalog.OFF.label)
        waitForState("the shader off") { it.shader.spec == ShaderCatalog.OFF }
    }

    /**
     * VIEW → VIEWPORT: a pinch makes the picture smaller, FIT makes it as big
     * as it goes, and the padlock locks it; MAX VIEWPORT makes it as big again.
     * The size is read as the app keeps it.
     */
    @Test
    fun theViewportPinchesSmallerFitsAndLocks() = app.check {
        startIIe { view.gameViewportScale = FULL_SCALE }
        // Back to full size even if the check fails, so the next check's toolbar shows every button.
        try {
            pinchAndLock()
        } finally {
            settings.view.gameViewportScale = FULL_SCALE
        }
    }

    private fun TourDriver.pinchAndLock() {
        tap("VIEW")
        tap("VIEWPORT")
        val fit = find(By.text(FIT)) ?: throw TourError("VIEWPORT shows no $FIT (on screen: ${textsOnScreen()})")
        pinchPicture(fit)
        waitUntil("the picture smaller after a pinch") { settings.view.gameViewportScale < PINCHED_SCALE }
        tap(FIT)
        waitUntil("the picture as big as it goes after $FIT") { settings.view.gameViewportScale == FULL_SCALE }
        pinchPicture(fit)
        waitUntil("the picture smaller after a second pinch") { settings.view.gameViewportScale < PINCHED_SCALE }
        padlock().click()
        waitUntil("$FIT gone with the padlock locked") { !has(FIT, timeoutMs = 0) }
        tapToolbar("VIEW")
        find(By.clickable(true).hasDescendant(By.text("VIEWPORT")).hasDescendant(By.text("LOCKED")))
            ?: throw TourError("VIEWPORT doesn't say LOCKED (on screen: ${textsOnScreen()})")
        tap("MAX VIEWPORT")
        waitUntil("the picture as big as it goes after MAX VIEWPORT") { settings.view.gameViewportScale == FULL_SCALE }
    }

    /**
     * HELP → HINTS: switched on and RESET HINTS, a hint shows and is kept as
     * seen; a tap closes it; switched off again.
     */
    @Test
    fun hintsSwitchedOnShowAndATapClosesThem() = app.check {
        launch()
        tap("HELP")
        tap("HINTS")
        waitUntil("hints on kept") { settings.hints.enabled }
        find(By.clickable(true).hasDescendant(By.text("HINTS")).hasDescendant(By.text("ON")))
            ?: throw TourError("HINTS doesn't say ON (on screen: ${textsOnScreen()})")
        tap("RESET HINTS")
        waitUntil("every hint unseen") { settings.hints.seen.isEmpty() }
        val bubble = find(By.text(HINT_FOOTER), HINT_MS) ?: throw TourError("no hint showed (on screen: ${textsOnScreen()})")
        if (settings.hints.seen.isEmpty()) throw TourError("the hint showing wasn't kept as seen")
        bubble.click()
        waitUntil("the hint closed after a tap") { !has(HINT_FOOTER, timeoutMs = 0) }
        tap("HELP")
        tap("HINTS")
        waitUntil("hints off kept") { !settings.hints.enabled }
    }

    /** HELP → ABOUT names the version installed and closes; its help button opens the help in another app. */
    @Test
    fun aboutNamesTheVersionAndOpensTheHelp() = app.check {
        launch()
        val version = checkContext.packageManager.getPackageInfo(checkContext.packageName, 0).versionName
        tap("HELP")
        tap("ABOUT")
        find(By.textEndsWith(" v$version")) ?: throw TourError("ABOUT doesn't name v$version (on screen: ${textsOnScreen()})")
        tap("CLOSE")
        waitUntil("ABOUT closed") { findAllNow(By.textStartsWith(OPEN_HELP)).isEmpty() }
        tap("HELP")
        tap("ABOUT")
        (find(By.textStartsWith(OPEN_HELP)) ?: throw TourError("ABOUT has no $OPEN_HELP button")).click()
        waitUntil("the help open in another app") { packageInFront != checkContext.packageName }
        // Back to the app, so the next check doesn't start under the browser.
        repeat(BACKS_TO_APP) { if (packageInFront != checkContext.packageName) back() }
        waitUntil("the app in front again") { packageInFront == checkContext.packageName }
    }

    // --- Steps ---

    /** Rows of inverse digits from BASIC: a picture with plenty for a shader to change. */
    private fun TourDriver.fillScreen() {
        typeOnHardwareKeyboard("INVERSE")
        repeat(FILL_LINES) { typeOnHardwareKeyboard("PRINT $FILL_NUMBER") }
        waitForScreenLine(FILL_NUMBER, ANSWER_MS)
    }

    /**
     * A pinch in on the game picture, which has [fit] at its top right
     * corner and the toolbar under it: level with its middle, from well
     * apart to close together.
     */
    private fun TourDriver.pinchPicture(fit: UiObject2) {
        val corner = fit.visibleBounds
        val toolbarTop = find(By.desc("System"))?.visibleBounds ?: throw TourError("no toolbar")
        val height = toolbarTop.top - corner.top
        val center = Point((toolbarTop.left + corner.right) / 2, (corner.top + toolbarTop.top) / 2)
        pinch(center, fromHalfSpan = (height * PINCH_FROM).toInt(), toHalfSpan = (height * PINCH_TO).toInt())
    }

    /** VIEWPORT's padlock, by its label. */
    private fun TourDriver.padlock(): UiObject2 =
        find(By.desc(VIEWPORT_LOCK)) ?: throw TourError("no padlock (on screen: ${textsOnScreen()})")

    /** The share of the screen's pixels that differ between [a] and [b], by more than JPEG-like noise. */
    private fun changedPixels(a: Bitmap, b: Bitmap): Double {
        if (a.width != b.width || a.height != b.height) throw TourError("the screen changed size between shots")
        val first = IntArray(a.width * a.height).also { a.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
        val second = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        val changed = first.indices.count { i ->
            val x = first[i]
            val y = second[i]
            CHANNEL_SHIFTS.any { shift -> abs((x shr shift and 0xFF) - (y shr shift and 0xFF)) > PIXEL_TOLERANCE }
        }
        return changed.toDouble() / first.size
    }

    private fun percent(share: Double) = "%.2f%%".format(share * 100)

    private companion object {
        const val CANT_VIBRATE = "THIS DEVICE CAN'T VIBRATE."
        /** LENGTH's range is [TouchHaptics.MIN_LENGTH_MS] to [TouchHaptics.MAX_LENGTH_MS]: half of it at least. */
        const val LENGTH_TRAVEL_MS = (TouchHaptics.MAX_LENGTH_MS - TouchHaptics.MIN_LENGTH_MS) / 2
        const val FILL_LINES = 10
        const val FILL_NUMBER = "888888888"
        /** Longer than the cursor's blink: what the screen changes by itself. */
        const val CURSOR_BLINK_MS = 1_200L
        /** A shader changes this many times what the screen changes by itself, and this share of it at least. */
        const val SHADER_OVER_BLINK = 10.0
        const val SHADER_MIN_CHANGED = 0.002
        /** A colour channel differs by more than this: not the same pixel. */
        const val PIXEL_TOLERANCE = 24
        val CHANNEL_SHIFTS = intArrayOf(16, 8, 0)
        const val FIT = "FIT"
        const val FULL_SCALE = 1f
        /** Below this, a pinch made the picture smaller (it goes down to 0.65). */
        const val PINCHED_SCALE = 0.9f
        /** A pinch's fingers start this share of the picture's height either side of its middle, and end this. */
        const val PINCH_FROM = 0.4
        const val PINCH_TO = 0.1
        const val HINT_FOOTER = "Tap anywhere to close · HELP → HINTS turns hints off"
        /** A hint waits to settle, then the screen's hint clock ticks: well within this. */
        const val HINT_MS = 15_000L
        const val OPEN_HELP = "OPEN HELP"
        /** The browser's back presses that reach the app again: the help page, then any page it redirected through. */
        const val BACKS_TO_APP = 3
    }
}
