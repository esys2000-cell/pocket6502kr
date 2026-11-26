package com.rainbowdev.pocket.online

import org.junit.Assert.assertEquals
import org.junit.Test

/** An archive's titles shelved by letter ([LetterShelves]). */
class LetterShelvesTest {
    @Test
    fun aTitleIsOnItsFirstLetterOrDigitsShelf() {
        assertEquals("B", LetterShelves.of("Boulder Dash"))
        assertEquals("quotes and the like come before the letter", "B", LetterShelves.of("'Bruce' Lee"))
        assertEquals(LetterShelves.OTHERS, LetterShelves.of("3-D Pac"))
        assertEquals("a letter outside A to Z", LetterShelves.OTHERS, LetterShelves.of("Ölmühle"))
    }

    @Test
    fun theShelvesAreTheLettersInOrderThenTheOthers() {
        assertEquals(listOf("B", "E", LetterShelves.OTHERS), LetterShelves.filledBy(listOf("Elite", "3-D Pac", "Boulder Dash", "Bruce Lee")))
    }
}
