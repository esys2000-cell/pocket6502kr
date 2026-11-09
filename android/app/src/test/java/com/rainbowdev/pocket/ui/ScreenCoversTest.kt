package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.design.hints.HintLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenCoversTest {

    @Test
    fun `nothing open - the game runs and hints are for it`() {
        val covers = ScreenCovers()
        assertFalse(covers.pausesGame)
        assertEquals(HintLayer.GAME, covers.hintFront)
    }

    @Test
    fun `every screen and dialog over the game pauses it`() {
        listOf(
            ScreenCovers(profileScreens = true),
            ScreenCovers(diskLibrary = true),
            ScreenCovers(romSetup = true),
            ScreenCovers(about = true),
            ScreenCovers(saveStatesBusy = true),
            ScreenCovers(resizingViewport = true),
            ScreenCovers(error = true),
            ScreenCovers(pastePreview = true),
            ScreenCovers(controllerPrompt = true),
            ScreenCovers(familyDialog = true)
        ).forEach { assertTrue(it.toString(), it.pausesGame) }
    }

    @Test
    fun `a toolbar menu or quick swap pauses through MENU, not here`() {
        assertFalse(ScreenCovers(toolbarMenu = true).pausesGame)
        assertFalse(ScreenCovers(quickSwap = true).pausesGame)
    }

    @Test
    fun `menus, popups and busy screens hide hints`() {
        listOf(
            ScreenCovers(toolbarMenu = true),
            ScreenCovers(quickSwap = true),
            ScreenCovers(romSetup = true, romSetupBusy = true),
            ScreenCovers(about = true),
            ScreenCovers(saveStates = true, saveStatesBusy = true),
            ScreenCovers(error = true),
            ScreenCovers(controllerPrompt = true),
            ScreenCovers(familyDialog = true),
            ScreenCovers(profileManager = true, profileScreens = true)
        ).forEach { assertNull(it.toString(), it.hintFront) }
    }

    @Test
    fun `hints are for the screen in front`() {
        assertEquals(HintLayer.ROM_SETUP, ScreenCovers(romSetup = true, diskLibrary = true).hintFront)
        assertEquals(HintLayer.SAVE_STATES, ScreenCovers(saveStates = true, diskLibrary = true).hintFront)
        assertEquals(HintLayer.LIBRARY, ScreenCovers(diskLibrary = true).hintFront)
        assertEquals(HintLayer.EDITOR, ScreenCovers(profileEditor = true, profileScreens = true).hintFront)
    }
}
