package com.rainbowdev.pocket.words

import org.junit.Assert.assertEquals
import org.junit.Test

class WordsLineTest {

    @Test
    fun pickPutsTheWordInPlaceOfTheSpelling() {
        val line = WordsLine(listOf("take"), "la")
        assertEquals(WordsLine(listOf("take", "lamp")), line.pick("lamp"))
    }

    @Test
    fun deleteUndoesPressesThenReopensTheLastWord() {
        var line = WordsLine(listOf("take"), "l")
        line = line.delete()
        assertEquals(WordsLine(listOf("take")), line)
        line = line.delete()
        assertEquals(WordsLine(typing = "take"), line)
        line = line.delete()
        assertEquals("tak", line.typing)
        assertEquals(WordsLine(), WordsLine().delete())
    }

    @Test
    fun theCommandIsTheWordsWithSingleSpaces() {
        assertEquals("take lamp", WordsLine(listOf("take"), "lamp").command)
        assertEquals("take", WordsLine(listOf("take")).command)
        assertEquals("", WordsLine().command)
    }
}
