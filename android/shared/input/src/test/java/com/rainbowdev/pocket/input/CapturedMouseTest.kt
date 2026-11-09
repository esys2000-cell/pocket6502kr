package com.rainbowdev.pocket.input

import android.view.KeyEvent
import android.view.MotionEvent
import com.rainbowdev.pocket.core.FAKE_TERMS
import com.rainbowdev.pocket.core.GRAND_TERMS
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturedMouseTest {
    /** Each move: dx, dy and the machine buttons held ([com.rainbowdev.pocket.core.MouseButtons.mask]). */
    private val sent = mutableListOf<Triple<Int, Int, Int>>()
    private val notices = mutableListOf<String>()
    private val shown = mutableListOf<MouseUi>()
    private var syncs = 0
    private var gameInput = true
    private var terms = FAKE_TERMS

    /** A mouse in a window that has focus, unless [focused] is false. */
    private fun mouse(buttons: Int = 1, focused: Boolean = true) = CapturedMouse(
        machineButtons = { buttons },
        gameInput = { gameInput },
        move = { dx, dy, held -> sent += Triple(dx, dy, held.mask) },
        sync = { syncs++ },
        shown = { shown += it },
        notice = { notices += it },
        terms = { terms }
    ).apply { if (focused) windowFocusChanged(true) }

    private val left = MotionEvent.BUTTON_PRIMARY
    private val right = MotionEvent.BUTTON_SECONDARY
    private val middle = MotionEvent.BUTTON_TERTIARY

    /** Whether [flow] emitted while [action] ran. */
    private fun emitted(flow: SharedFlow<Unit>, action: () -> Unit): Boolean = runBlocking {
        var seen = false
        val listening = launch(start = CoroutineStart.UNDISPATCHED) { flow.collect { seen = true } }
        action()
        yield()
        listening.cancel()
        seen
    }

    private fun captureAsked(m: CapturedMouse, action: () -> Unit) = emitted(m.requests, action)

    private fun releaseAsked(m: CapturedMouse, action: () -> Unit) = emitted(m.releases, action)

    @Test
    fun aClickCapturesOnlyAMachineWithAMouseWhileTheGameTakesInput() {
        assertTrue(mouse(1).let { m -> captureAsked(m) { m.click(left) } })
        assertFalse(mouse(0).let { m -> captureAsked(m) { m.click(left) } })
        gameInput = false
        assertFalse(mouse(1).let { m -> captureAsked(m) { m.click(left) } })
    }

    /** Split screen: the click moves the focus, and Android ignores a capture asked for before it. */
    @Test
    fun aClickBeforeTheWindowsFocusAsksOnceTheFocusArrives() {
        val m = mouse(1, focused = false)
        assertFalse(captureAsked(m) { m.click(left) })
        assertTrue(captureAsked(m) { m.windowFocusChanged(true) })
        assertFalse(captureAsked(m) { m.windowFocusChanged(true) })
    }

    @Test
    fun aClickWaitingForFocusIsDroppedWhenTheFocusGoesElsewhere() {
        val m = mouse(1, focused = false)
        m.click(left)
        assertFalse(captureAsked(m) { m.windowFocusChanged(false) })
        assertFalse(captureAsked(m) { m.windowFocusChanged(true) })
    }

    @Test
    fun aClickWaitingForFocusIsDroppedByATouchOrWhenTheGameStopsTakingInput() {
        val touched = mouse(1, focused = false)
        touched.click(left)
        touched.free()
        assertFalse(captureAsked(touched) { touched.windowFocusChanged(true) })

        val menu = mouse(1, focused = false)
        menu.click(left)
        gameInput = false
        assertFalse(captureAsked(menu) { menu.windowFocusChanged(true) })
    }

    @Test
    fun capturingSyncsThePointerShowsTheBadgeAndSaysHowToFreeIt() {
        val m = mouse(1)
        m.captureChanged(true)
        assertTrue(m.captured)
        assertEquals(1, syncs)
        assertEquals(MouseUi(captured = true), shown.last())
        assertEquals(listOf("Mouse captured. Right-click or F12 frees it."), notices)
        assertFalse(captureAsked(m) { m.click(left) })
    }

    /** No focus for the capture (the 2026-11-06 log): said, and the next click tries again. */
    @Test
    fun aFailedCaptureSaysSoAndCanBeTriedAgain() {
        val m = mouse(1)
        assertTrue(captureAsked(m) { m.click(left) })
        m.captureFailed()
        assertFalse(m.captured)
        assertEquals(listOf("The mouse couldn't be captured. Touch the Orb's screen to move the pointer."), notices)
        assertTrue(captureAsked(m) { m.click(left) })
    }

    /** The note names the machine chosen when it's said, not when the mouse was made. */
    @Test
    fun aFailedCaptureNamesTheMachineChosenNow() {
        val m = mouse(1)
        terms = GRAND_TERMS
        m.click(left)
        m.captureFailed()
        assertEquals(listOf("The mouse couldn't be captured. Touch the Grand's screen to move the pointer."), notices)
    }

    @Test
    fun theWordsNameTheFirstButtonTheMachineLacks() {
        assertEquals("Right-click or F12 frees it.", CapturedMouse.freeWords(1))
        assertEquals("Middle-click or F12 frees it.", CapturedMouse.freeWords(2))
        assertEquals("F12 frees it.", CapturedMouse.freeWords(3))
    }

    @Test
    fun movesGoToTheMachineKeepingFractions() {
        val m = mouse(1)
        m.captureChanged(true)
        m.motion(2.5f, -1f, 0)
        m.motion(0.5f, 0f, 0)
        assertEquals(listOf(Triple(2, -1, 0), Triple(1, 0, 0)), sent)
    }

    @Test
    fun theCapturingClickIsntAPressButTheNextOneIs() {
        val m = mouse(1)
        m.click(left)
        m.captureChanged(true)
        m.motion(0f, 0f, left)               // still held from the click that captured
        assertTrue(sent.isEmpty())
        m.motion(0f, 0f, 0)                  // let go
        m.motion(0f, 0f, left)               // a real click
        m.motion(3f, 0f, left)               // a drag
        m.motion(0f, 0f, 0)
        assertEquals(listOf(Triple(0, 0, 1), Triple(3, 0, 1), Triple(0, 0, 0)), sent)
    }

    @Test
    fun onTheGrandTheRightAndMiddleButtonsFreeTheMouse() {
        val m = mouse(1)
        m.captureChanged(true)
        assertTrue(releaseAsked(m) { m.motion(0f, 0f, right) })
        assertTrue(releaseAsked(m) { m.motion(0f, 0f, middle) })
        assertTrue(sent.isEmpty())
    }

    @Test
    fun onATwoButtonMachineTheRightButtonIsItsAndTheMiddleFreesIt() {
        val m = mouse(2)
        m.captureChanged(true)
        assertFalse(releaseAsked(m) { m.motion(0f, 0f, right) })
        assertEquals("the machine's button 1", listOf(Triple(0, 0, 2)), sent)
        assertTrue(releaseAsked(m) { m.motion(0f, 0f, middle) })
    }

    @Test
    fun f12FreesACapturedMouseOnlyAndIsTaken() {
        val m = mouse(1)
        assertFalse(m.key(KeyEvent.KEYCODE_F12))
        m.captureChanged(true)
        assertFalse(m.key(KeyEvent.KEYCODE_A))
        var taken = false
        assertTrue(releaseAsked(m) { taken = m.key(KeyEvent.KEYCODE_F12) })
        assertTrue(taken)
    }

    @Test
    fun losingTheCaptureLetsGoOfAHeldButtonAndHidesTheBadge() {
        val m = mouse(1)
        m.captureChanged(true)
        m.motion(0f, 0f, 0)
        m.motion(0f, 0f, left)
        m.captureChanged(false)
        assertEquals(Triple(0, 0, 0), sent.last())
        assertEquals(MouseUi(captured = false), shown.last())
        m.motion(5f, 5f, 0)                  // after the capture: nothing goes
        assertEquals(2, sent.size)
    }

    @Test
    fun freeingWhenNotCapturedAsksNothing() {
        val m = mouse(1)
        assertFalse(releaseAsked(m) { m.free() })
    }

    @Test
    fun aMouseOverThePictureIsShownOnceUntilItLeaves() {
        val m = mouse(1)
        m.over(true)
        m.over(true)
        m.over(false)
        assertEquals(listOf(MouseUi(over = true), MouseUi(over = false)), shown)
        assertTrue(notices.isEmpty())
    }
}
