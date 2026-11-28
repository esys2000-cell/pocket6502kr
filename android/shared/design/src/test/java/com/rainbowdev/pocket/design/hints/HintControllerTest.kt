package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which hint shows, and when (HINTS_DESIGN.md). */
class HintControllerTest {
    private val store = object : HintStore {
        override var enabled = true
        override var seen = emptySet<String>()
    }
    private val hints = HintController(store) { FakeHints.SHARED }
    private var now = 1_000L

    private val inController = HintSignals(front = HintLayer.GAME, controllerMode = true, controllerConnected = true)
    private val strips = setOf(HintTarget.LEFT_STRIP, HintTarget.RIGHT_STRIP)

    /** Feeds [signals] and lets [ms] pass, ticking like the screen does. */
    private fun run(signals: HintSignals, onScreen: Set<HintTarget> = strips, ms: Long = HintController.SETTLE_MS) {
        hints.update(signals, onScreen, now)
        val end = now + ms
        while (now < end) {
            now += 100
            hints.tick(now, onScreen)
        }
    }

    @Test
    fun aDueHintShowsOnceItHasSettled() {
        hints.update(inController, strips, now)
        assertNull(hints.current)
        run(inController)
        assertEquals(HintId.CONTROLLER_MODE, hints.current?.id)
    }

    @Test
    fun aShownHintIsSavedAsSeenAndNeverShowsAgain() {
        run(inController)
        assertEquals(setOf("controller_mode"), store.seen)
        hints.dismiss(now)
        // CONTROLLER has a second hint, which comes next and then goes the same way.
        run(inController, ms = HintController.GAP_MS + HintController.SETTLE_MS + 200)
        assertEquals(HintId.PROFILE_CHOICE, hints.current?.id)
        hints.dismiss(now)
        run(HintSignals())
        run(inController, ms = 5_000)
        assertNull("both were seen", hints.current)
    }

    private val inLibrary = HintSignals(front = HintLayer.LIBRARY)
    private val gridCards = setOf(HintTarget.GRID_CARDS)

    @Test
    fun aHintThatStaysOnScrollStaysThroughAScroll() {
        run(inLibrary, gridCards)
        assertEquals(HintId.GRID_HOLD_TO_SELECT, hints.current?.id)

        hints.touchDown(now)
        assertEquals("the finger going down doesn't close it", HintId.GRID_HOLD_TO_SELECT, hints.current?.id)
        hints.touchEnded(now + 400, moved = true)
        assertEquals("a scroll leaves it up", HintId.GRID_HOLD_TO_SELECT, hints.current?.id)
    }

    @Test
    fun aTapOrAHoldClosesAHintThatStaysOnScroll() {
        run(inLibrary, gridCards)
        hints.touchDown(now)
        hints.touchEnded(now + 100, moved = false)
        assertNull("a tap or a long press closes it", hints.current)
    }

    @Test
    fun aHintThatStaysOnScrollIsUsedUpAsItAppearsAndNeverComesBack() {
        run(inLibrary, gridCards)
        assertEquals("seen as it appeared", setOf("grid_hold_to_select"), store.seen)
        hints.touchDown(now)
        hints.touchEnded(now, moved = false)
        run(inLibrary, gridCards, ms = 5_000)
        assertNull(hints.current)
    }

    @Test
    fun aKeyPressClosesAnyHintEvenOneThatStaysOnScroll() {
        run(inLibrary, gridCards)
        assertEquals(HintId.GRID_HOLD_TO_SELECT, hints.current?.id)
        hints.keyPressed(now)
        assertNull("a controller's press is a tap, not a scroll", hints.current)
    }

    @Test
    fun aHintThatAppearsDuringATouchIsntClosedWhenItLifts() {
        hints.touchDown(now)
        run(inLibrary, gridCards)
        assertEquals(HintId.GRID_HOLD_TO_SELECT, hints.current?.id)
        hints.touchEnded(now, moved = false)
        assertEquals("that touch was before it showed", HintId.GRID_HOLD_TO_SELECT, hints.current?.id)
    }

    @Test
    fun anyOtherHintGoesAsTheFingerGoesDown() {
        run(inController)
        hints.touchDown(now)
        assertNull("out of the way at once, scroll or not", hints.current)
        assertEquals("seen as it appeared", setOf("controller_mode"), store.seen)
    }

    @Test
    fun noTargetOnScreenNoHint() {
        run(inController, onScreen = emptySet(), ms = 2_000)
        assertNull(hints.current)
    }

    @Test
    fun aHintWithTwoTargetsNeedsBoth() {
        run(inController, onScreen = setOf(HintTarget.LEFT_STRIP), ms = 2_000)
        assertNull(hints.current)
    }

    @Test
    fun aHintGoesWhenItIsNoLongerDue() {
        run(inController)
        run(inController.copy(front = null), ms = 100)
        assertNull(hints.current)
    }

    @Test
    fun aHintGoesAfterItsTime() {
        run(inController)
        run(inController, ms = HintController.SHOW_MS)
        assertNull(hints.current)
    }

    @Test
    fun theNextHintWaitsForTheGap() {
        run(inController)
        hints.dismiss(now)
        run(inController, ms = HintController.GAP_MS - 100)
        assertNull(hints.current)
        run(inController, ms = 100 + HintController.SETTLE_MS + 100)
        assertEquals(HintId.PROFILE_CHOICE, hints.current?.id)
    }

    @Test
    fun noControllerConnectedShowsTheWarningFirst() {
        run(inController.copy(controllerConnected = false))
        assertEquals(HintId.NO_CONTROLLER, hints.current?.id)
        assertTrue(hints.current!!.warning)
    }

    @Test
    fun turnedOffNothingShowsAndTheSettingIsSaved() {
        hints.switchOn(false)
        assertFalse(store.enabled)
        run(inController, ms = 2_000)
        assertNull(hints.current)
    }

    @Test
    fun turningOffClosesTheHintShowing() {
        run(inController)
        hints.switchOn(false)
        assertNull(hints.current)
    }

    @Test
    fun resetShowsSeenHintsAgain() {
        run(inController)
        hints.dismiss(now)
        hints.resetSeen()
        assertTrue(store.seen.isEmpty())
        run(HintSignals(), ms = HintController.GAP_MS)
        run(inController)
        assertEquals(HintId.CONTROLLER_MODE, hints.current?.id)
    }

    @Test
    fun aHintPassingThroughDoesNotFlash() {
        hints.update(inController, strips, now)
        now += HintController.SETTLE_MS / 2
        hints.update(HintSignals(), strips, now)
        now += HintController.SETTLE_MS
        hints.update(inController, strips, now)
        assertNull(hints.current)
    }

    @Test
    fun aHintOnlyShowsOnItsOwnLayer() {
        // The library's A-Z strip is tagged, but the game screen is in front.
        val az = setOf(HintTarget.LIBRARY_AZ)
        run(HintSignals(front = HintLayer.GAME), az, ms = 2_000)
        assertNull(hints.current)
        run(HintSignals(front = HintLayer.LIBRARY), az, ms = HintController.SETTLE_MS + 200)
        assertEquals(HintId.LIBRARY_AZ, hints.current?.id)
    }

    @Test
    fun anOpenPopupHidesTheScreensHintsAndShowsItsOwn() {
        val popup = HintTargets()
        hints.attach(popup, dialog = true)
        // A game screen hint is due, but the popup is in front.
        run(inController, ms = 2_000)
        assertNull(hints.current)
        run(inController, strips + HintTarget.DIALOG_ORIGINAL_NAME, ms = HintController.SETTLE_MS + 200)
        assertEquals(HintId.DIALOG_RENAME, hints.current?.id)
        hints.detach(popup)
        hints.dismiss(now)
        run(inController, ms = HintController.GAP_MS + HintController.SETTLE_MS + 200)
        assertEquals(HintId.CONTROLLER_MODE, hints.current?.id)
    }

    @Test
    fun theSaveReminderWaitsFiveMinutes() {
        val playing = HintSignals(front = HintLayer.GAME, running = true)
        val game = setOf(HintTarget.SAVES_BUTTON)
        run(playing, game, ms = 4 * 60_000L)
        assertNull(hints.current)
        run(playing, game, ms = 60_000L + 200)
        assertEquals(HintId.SAVE_REMINDER, hints.current?.id)
    }
}
