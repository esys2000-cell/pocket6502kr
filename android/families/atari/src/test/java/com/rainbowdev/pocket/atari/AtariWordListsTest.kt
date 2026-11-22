package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.words.WordList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Atari BASIC's word list, as WORDS loads it from the family's assets. */
class AtariWordListsTest {
    private val file = File("src/main/assets/${AtariWordLists.BASIC.asset}")
    private val list = WordList.parse(file.readText())

    @Test
    fun theListLoadsWhole() {
        val lines = file.readLines().filter { it.isNotEmpty() }
        assertEquals("every line is a word", lines.size, list.words.size)
        assertEquals("each word once", list.words.size, list.words.map { it.text }.toSet().size)
        for (word in list.words) {
            assertEquals("${word.text} lower case", word.text.lowercase(), word.text)
            assertTrue("${word.text} scored 0–1", word.score in 0.0..1.0)
        }
    }

    @Test
    fun theAtariCanTypeEveryWord() {
        val untypable = list.words.map { it.text }.filter { word -> word.any { AtariKeyboard.strokeFor(it.toString()) == null } }
        assertEquals(emptyList<String>(), untypable)
    }
}
