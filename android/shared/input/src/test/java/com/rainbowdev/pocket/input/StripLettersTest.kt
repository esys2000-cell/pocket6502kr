package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.LetterLayout
import org.junit.Assert.assertEquals
import org.junit.Test

class StripLettersTest {
    @Test
    fun nextGoesOnToTheNextLayoutAndKeepsIt() {
        val kept = mutableListOf<LetterLayout>()
        val letters = StripLetters(LetterLayout.ALPHABET, kept::add)
        assertEquals(LetterLayout.ALPHABET, letters.layout)
        letters.next()
        assertEquals(LetterLayout.ALPHABET.next, letters.layout)
        assertEquals(listOf(LetterLayout.ALPHABET.next), kept)
    }
}
