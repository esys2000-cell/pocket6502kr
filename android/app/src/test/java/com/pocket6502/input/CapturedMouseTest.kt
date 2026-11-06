package com.pocket6502.input

import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturedMouseTest {
    private val sent = mutableListOf<Triple<Int, Int, Boolean>>()
    private val notices = mutableListOf<String>()
    private val shown = mutableListOf<MouseUi>()
    private var syncs = 0
    private var gameInput = true

    private fun mouse(buttons: Int = 1) = CapturedMouse(
        machineButtons = { buttons },
        gameInput = { gameInput },
        move = { dx, dy, down -> sent += Triple(dx, dy, down) },
        sync = { syncs++ },
        shown = { shown += it },
        notice = { notices += it }
    )

    private val left = MotionEvent.BUTTON_PRIMARY
    private val right = MotionEvent.BUTTON_SECONDARY
    private val middle = MotionEvent.BUTTON_TERTIARY

    /** Whether [m] asked for the capture to be released while [action] ran. */
    private fun releaseAsked(m: CapturedMouse, action: () -> Unit): Boolean = runBlocking {
        var asked = false
        val listening = launch(start = CoroutineStart.UNDISPATCHED) { m.releases.collect { asked = true } }
        action()
        yield()
        listening.cancel()
        asked
    }

    @Test
    fun aClickCapturesOnlyAMachineWithAMouseWhileTheGameTakesInput() {
        assertTrue(mouse(1).click(left))
        assertFalse(mouse(0).click(left))
        gameInput = false
        assertFalse(mouse(1).click(left))
    }

    @Test
    fun capturingSyncsThePointerShowsTheBadgeAndSaysHowToFreeIt() {
        val m = mouse(1)
        m.captureChanged(true)
        assertTrue(m.captured)
        assertEquals(1, syncs)
        assertEquals(MouseUi(captured = true), shown.last())
        assertEquals(listOf("Mouse captured. Right-click or F12 frees it."), notices)
        assertFalse(m.click(left))
    }

    /** No focus for the capture (the 2026-11-06 log): said, and the next click tries again. */
    @Test
    fun aFailedCaptureSaysSoAndCanBeTriedAgain() {
        val m = mouse(1)
        assertTrue(m.click(left))
        m.captureFailed()
        assertFalse(m.captured)
        assertEquals(listOf("The mouse couldn't be captured. Touch the Apple's screen to move the pointer."), notices)
        assertTrue(m.click(left))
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
        assertEquals(listOf(Triple(2, -1, false), Triple(1, 0, false)), sent)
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
        assertEquals(listOf(Triple(0, 0, true), Triple(3, 0, true), Triple(0, 0, false)), sent)
    }

    @Test
    fun onTheIigsTheRightAndMiddleButtonsFreeTheMouse() {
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
        assertEquals(Triple(0, 0, false), sent.last())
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
