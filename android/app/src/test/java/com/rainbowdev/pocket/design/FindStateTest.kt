package com.rainbowdev.pocket.design

import com.rainbowdev.pocket.core.Pocket6502Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FindStateTest {
    @Test
    fun closedAndEmptyAtFirst() {
        val find = FindState()
        assertFalse(find.open)
        assertFalse(find.filtering)
        assertTrue(find.matches("anything"))
    }

    @Test
    fun findOpensTheBoxAndKeepsTheText() {
        val find = FindState(query = "lode").opened()
        assertTrue(find.open)
        assertEquals("lode", find.query)
    }

    @Test
    fun theListFollowsWhatIsTypedWithNoFilterStep() {
        val find = FindState().opened().typed("run")
        assertTrue(find.filtering)
        assertTrue(find.matches("Lode Runner"))
        assertFalse(find.matches("Choplifter"))
    }

    @Test
    fun matchingIgnoresCaseAndSpacesAtTheEnds() {
        val find = FindState().typed("  LoDe ")
        assertEquals("LoDe", find.needle)
        assertTrue(find.matches("lode runner"))
    }

    @Test
    fun onlySpacesTypedMatchesEverything() {
        val find = FindState().typed("   ")
        assertFalse(find.filtering)
        assertTrue(find.matches("Karateka"))
    }

    @Test
    fun anyOfTheTextsCanMatchAndNullsAreSkipped() {
        val find = FindState().typed("choplifter")
        assertTrue(find.matches("Angel-1", null, "angel-1_choplifter_minitman.dsk"))
        assertTrue(find.matches(listOf(null, "Choplifter")))
        assertFalse(find.matches(null, "Drol"))
    }

    @Test
    fun typingStopsAtTheLimit() {
        val find = FindState().typed("x".repeat(Pocket6502Constants.MAX_SEARCH_LENGTH + 20))
        assertEquals(Pocket6502Constants.MAX_SEARCH_LENGTH, find.query.length)
    }

    @Test
    fun clearEmptiesAndClosesTheBox() {
        val find = FindState().opened().typed("pac").cleared()
        assertEquals(FindState(), find)
    }
}
