package com.rainbowdev.pocket.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderLandingTest {
    @Test
    fun goingDownIntoAFolderLandsInsideIt() {
        assertEquals(FolderLanding.Inside, FolderLanding.between(listOf("GAMES"), listOf("GAMES", "ARCADE")))
        assertEquals("from the top too", FolderLanding.Inside, FolderLanding.between(emptyList(), listOf("GAMES")))
    }

    @Test
    fun goingUpLandsOnTheFolderItCameOutOf() {
        assertEquals(FolderLanding.OutOf("ARCADE"), FolderLanding.between(listOf("GAMES", "ARCADE"), listOf("GAMES")))
        assertEquals("to the top", FolderLanding.OutOf("GAMES"), FolderLanding.between(listOf("GAMES", "ARCADE"), emptyList()))
    }

    @Test
    fun theSameFolderReadAgainOrAnotherOneIsntAMove() {
        assertNull(FolderLanding.between(listOf("GAMES"), listOf("GAMES")))
        assertNull("a sideways jump: the screen gives the focus", FolderLanding.between(listOf("GAMES"), listOf("DEMOS")))
    }

    @Test
    fun insideLandsOnTheFirstEntryOrTheWayBackWhenEmpty() {
        assertEquals(0, FolderLanding.Inside.pick(listOf("A", "B")))
        assertNull("an empty folder: its way back", FolderLanding.Inside.pick(emptyList()))
    }

    @Test
    fun outOfLandsOnThatFolderElseTheFirstEntry() {
        assertEquals(2, FolderLanding.OutOf("ARCADE").pick(listOf("ADVENTURE", "ACTION", "ARCADE")))
        assertEquals("gone since: the first entry", 0, FolderLanding.OutOf("GONE").pick(listOf("ADVENTURE")))
    }
}
