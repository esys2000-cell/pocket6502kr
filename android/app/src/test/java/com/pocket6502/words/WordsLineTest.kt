package com.pocket6502.words

import org.junit.Assert.assertEquals
import org.junit.Test

class WordsLineTest {

    @Test
    fun pickPutsTheWordInPlaceOfTheSpelling() {
        val line = WordsLine(listOf("take"), English.keys("la"))
        assertEquals(WordsLine(listOf("take", "lamp")), line.pick("lamp"))
    }

    @Test
    fun deleteUndoesPressesThenReopensTheLastWord() {
        var line = WordsLine(listOf("take"), English.keys("l"))
        line = line.delete()
        assertEquals(WordsLine(listOf("take")), line)
        line = line.delete()
        assertEquals(WordsLine(typing = "take".map { WordKey.Exact(it) }), line)
        line = line.delete()
        assertEquals("tak", line.typing.joinToString("") { (it as WordKey.Exact).char.toString() })
        assertEquals(WordsLine(), WordsLine().delete())
    }

    @Test
    fun deletingTheLastLetterEndsLetterByLetter() {
        val line = WordsLine(typing = listOf(WordKey.Exact('x')), byLetter = true)
        assertEquals(WordsLine(), line.delete())
    }

    @Test
    fun theCommandIsTheWordsWithSingleSpaces() {
        assertEquals("take lamp", WordsLine(listOf("take")).command("lamp"))
        assertEquals("take", WordsLine(listOf("take")).command(""))
        assertEquals("", WordsLine().command(""))
    }
}
