package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class KeyboardCatalogTest {
    private val orb = OrbModel.CATALOG.keyboards

    @Test
    fun theTabsAreTheModelsKeyboardsInModelOrder() {
        assertEquals(
            listOf(OrbKeyboard.SMALL, OrbKeyboard.FULL, OrbKeyboard.GRAND),
            orb.all
        )
    }

    @Test
    fun aStoredIdNamesItsKeyboard() {
        OrbKeyboard.entries.forEach { assertSame(it, orb.byId(it.name)) }
        assertNull(orb.byId("MINI"))
    }

    @Test
    fun aKeyboardWorksWithTheModelsThatHaveIt() {
        assertEquals("Works with Mark I and Mark II", orb.worksWith(OrbKeyboard.SMALL))
        assertEquals("Works with Mark III and Mark III Plus", orb.worksWith(OrbKeyboard.FULL))
        assertEquals("Works with Grand", orb.worksWith(OrbKeyboard.GRAND))
    }

    @Test
    fun moreThanTwoModelsAreListedWithCommas() {
        val threeOnOneKeyboard = KeyboardCatalog(listOf(OrbModel.MARK_I, OrbModel.MARK_II, OrbModel.MARK_I), OrbModel.CATALOG.keyboards.profileFormat)
        assertEquals("Works with Mark I, Mark II and Mark I", threeOnOneKeyboard.worksWith(OrbKeyboard.SMALL))
    }
}
