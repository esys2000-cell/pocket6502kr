package com.rainbowdev.pocket.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarFocusTest {
    private val bar = BarFocus()

    @Test
    fun walkingRightFromSavesLandsOnLibraryThenInputsMenu() {
        assertEquals("LIBRARY isn't skipped for having no menu", BarButton.LIBRARY, bar.walk(BarButton.SAVES, right = true))
        assertNull("LIBRARY opens no menu", BarButton.LIBRARY.menu)
        assertEquals(BarButton.INPUT, bar.walk(BarButton.LIBRARY, right = true))
        assertEquals(ToolbarMenu.INPUT, BarButton.INPUT.menu)
    }

    @Test
    fun theWalkStopsAtEitherEndRatherThanGoingRound() {
        assertNull(bar.walk(BarButton.SYS, right = false))
        assertNull("HELP is the walk's end: the keyboard button isn't on it", bar.walk(BarButton.HELP, right = true))
    }

    @Test
    fun everyMenuHasItsButton() {
        assertEquals(ToolbarMenu.entries.toSet(), BarButton.entries.mapNotNull { it.menu }.toSet())
        ToolbarMenu.entries.forEach { assertEquals(it, BarButton.of(it).menu) }
    }

    @Test
    fun theDpadsLastPlaceCountsOnlyWhileItHasTheBar() {
        bar.focused(BarButton.VIEW, startScreen = false)
        assertEquals("Android's own pick while the game plays isn't the d-pad's", BarButton.SYS, bar.last)
        bar.chord()
        bar.focused(BarButton.VIEW, startScreen = false)
        assertEquals(BarButton.VIEW, bar.last)
    }

    @Test
    fun onTheStartScreenTheDpadsMovesOnTheBarCountToo() {
        bar.focused(BarButton.LIBRARY, startScreen = true)
        assertEquals(BarButton.LIBRARY, bar.last)
    }

    @Test
    fun bEndsTheWalkFirstThenLetsTheBarGo() {
        bar.chord()
        bar.walk(BarButton.SAVES, right = true)
        assertTrue(bar.takesBack(menuOpen = false))
        bar.back()
        assertNull("the walk ends, on the bar", bar.walkingAt)
        assertTrue("the bar still has the controller", bar.held)
        bar.back()
        assertFalse("then back to the game", bar.held)
        assertFalse(bar.takesBack(menuOpen = false))
    }

    @Test
    fun anOpenMenuTakesBItself() {
        bar.chord()
        assertFalse("B closes the menu first", bar.takesBack(menuOpen = true))
    }

    @Test
    fun aMenuDismissedReturnsToItsButtonOnlyWhileTheBarHasTheController() {
        bar.walk(BarButton.SYS, right = true)
        assertFalse(bar.dismissed())
        assertNull(bar.walkingAt)
        bar.chord()
        assertTrue(bar.dismissed())
    }

    @Test
    fun aChoiceOrATouchLetsTheBarGo() {
        bar.chord()
        bar.walk(BarButton.SYS, right = true)
        bar.done()
        assertFalse(bar.held)
        assertNull(bar.walkingAt)
        bar.chord()
        bar.touched()
        assertFalse(bar.held)
    }
}
