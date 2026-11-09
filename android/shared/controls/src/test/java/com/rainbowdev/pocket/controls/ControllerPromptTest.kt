package com.rainbowdev.pocket.controls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the "Controller found" dialog shows (CONTROLLER_INPUT_DESIGN.md, Part 3). */
class ControllerPromptTest {
    private var asked = emptySet<String>()
    private val prompt = ControllerPrompt(loadAsked = { asked }, saveAsked = { asked = it })
    private var found = 0

    private fun find(vararg connected: String = arrayOf("pad-1"), inController: Boolean = false) {
        prompt.onFound(++found, connected.toList(), inController)
    }

    @Test
    fun aNewControllerIsAskedAbout() {
        find()
        assertTrue(prompt.showing)
        assertEquals(setOf("pad-1"), asked)
    }

    @Test
    fun aControllerAskedAboutBeforeIsNotAskedAgain() {
        // A handheld's built-in controls: asked on the first launch only.
        asked = setOf("pad-1")
        find()
        assertFalse(prompt.showing)
    }

    @Test
    fun aNewControllerNextToAnOldOneIsAskedAbout() {
        asked = setOf("pad-1")
        find("pad-1", "pad-2")
        assertTrue(prompt.showing)
        assertEquals(setOf("pad-1", "pad-2"), asked)
    }

    @Test
    fun nothingWhenAlreadyInController() {
        find(inController = true)
        assertFalse(prompt.showing)
        assertEquals(emptySet<String>(), asked)
    }

    @Test
    fun oneDialogAtATime() {
        find("pad-1")
        find("pad-2")
        // Still the first question; pad-2 is asked about after it.
        assertEquals(setOf("pad-1"), asked)
    }

    @Test
    fun aRebuiltScreenDoesNotAskAgain() {
        prompt.onFound(1, listOf("pad-1"), inController = false)
        prompt.answer(yes = true)
        asked = emptySet()
        prompt.onFound(1, listOf("pad-1"), inController = false)
        assertFalse(prompt.showing)
    }

    @Test
    fun noLastsThisRun() {
        find()
        prompt.answer(yes = false)
        assertFalse(prompt.showing)
        find("pad-2")
        assertFalse(prompt.showing)
    }

    @Test
    fun yesDoesNotStopTheNextNewController() {
        find()
        prompt.answer(yes = true)
        find("pad-2")
        assertTrue(prompt.showing)
    }
}
