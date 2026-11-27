package com.rainbowdev.pocket.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarStopTest {
    @Test
    fun walkingRightFromSavesLandsOnLibraryThenInputsMenu() {
        assertEquals("LIBRARY isn't skipped for having no menu", BarStop.LIBRARY, BarStop.SAVES.step(right = true))
        assertNull("LIBRARY opens no menu", BarStop.LIBRARY.menu)
        assertEquals(BarStop.INPUT, BarStop.LIBRARY.step(right = true))
        assertEquals(ToolbarMenu.INPUT, BarStop.INPUT.menu)
    }

    @Test
    fun theWalkStopsAtEitherEndRatherThanGoingRound() {
        assertNull(BarStop.SYS.step(right = false))
        assertNull(BarStop.HELP.step(right = true))
    }

    @Test
    fun theStopsFollowTheBarsOrder() {
        assertEquals(listOf("SYS", "SAVES", "LIBRARY", "INPUT", "VIEW", "HELP"), BarStop.entries.map { it.name })
        assertEquals("every menu is a stop", ToolbarMenu.entries.toSet(), BarStop.entries.mapNotNull { it.menu }.toSet())
    }
}
