package com.rainbowdev.pocket.design.components

import com.rainbowdev.pocket.design.components.PaneRules.Edge
import com.rainbowdev.pocket.design.components.TypingRules.Press
import com.rainbowdev.pocket.design.components.TypingRules.Then
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRulesTest {
    @Test
    fun upOrDownIntoARowLandOnItsFirstItemEveryTime() {
        assertTrue(RowRules.entersOnFirst(Dpad.UP))
        assertTrue(RowRules.entersOnFirst(Dpad.DOWN))
        assertFalse("◀ ▶ into a row: the screen's (a pane switch), not the row's rule", RowRules.entersOnFirst(Dpad.LEFT))
        assertFalse("a request from code (a pane's memory) lands where it asks", RowRules.entersOnFirst(null))
    }

    @Test
    fun offARowsEndLeftOrRightStayUpOrDownLeave() {
        assertTrue(RowRules.staysOnLeaving(Dpad.LEFT))
        assertTrue(RowRules.staysOnLeaving(Dpad.RIGHT))
        assertFalse(RowRules.staysOnLeaving(Dpad.DOWN))
    }

    @Test
    fun steppingAlongARowTriesTheNearestFirstSoAGreyedOneIsPassedOver() {
        val row = listOf("icon", "name", "▲", "▼", "✕")
        assertEquals(listOf("▼", "✕"), RowRules.beyond(row, "▲", right = true))
        assertEquals(listOf("name", "icon"), RowRules.beyond(row, "▲", right = false))
        assertEquals("past the end: nothing", emptyList<String>(), RowRules.beyond(row, "✕", right = true))
        assertEquals("from an item that's gone: nothing", emptyList<String>(), RowRules.beyond(row, "gone", right = true))
    }

    @Test
    fun aPaneStopsUpAndDownAtItsEndsUnlessABarSitsBelow() {
        assertEquals(Edge.STAY, PaneRules.atEdge(Dpad.UP, hasBarBelow = true))
        assertEquals(Edge.STAY, PaneRules.atEdge(Dpad.DOWN, hasBarBelow = false))
        assertEquals("PROGRAMS: ▼ past the end onto SAVE", Edge.TO_BAR_BELOW, PaneRules.atEdge(Dpad.DOWN, hasBarBelow = true))
        assertEquals(Edge.LEAVE, PaneRules.atEdge(Dpad.LEFT, hasBarBelow = false))
    }

    @Test
    fun leftAndRightGoToThePaneBesideAmongThoseShownStoppingAtTheEnds() {
        val shown = listOf("drives", "files")
        assertEquals("files", PaneRules.beside(shown, "drives", right = true))
        assertNull("no pane past the last", PaneRules.beside(shown, "files", right = true))
        assertNull("the online pane while it's off the screen", PaneRules.beside(shown, "online", right = false))
    }

    @Test
    fun aTextBoxStartsTypingOnAAndStopsOnUpOrDownWhileTyping() {
        assertEquals(Then.START_TYPING, TypingRules.on(Press.CONFIRM, typing = false))
        assertEquals("A while typing is the keyboard's", Then.NOTHING, TypingRules.on(Press.CONFIRM, typing = true))
        assertEquals(Then.STOP_AND_MOVE, TypingRules.on(Press.DOWN, typing = true))
        assertEquals("▲ ▼ on the box: the d-pad passes over it", Then.NOTHING, TypingRules.on(Press.UP, typing = false))
    }
}
