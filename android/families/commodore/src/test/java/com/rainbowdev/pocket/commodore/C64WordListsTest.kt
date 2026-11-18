package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.words.LoadedWordList
import com.rainbowdev.pocket.words.Predictor
import com.rainbowdev.pocket.words.Vocabulary
import com.rainbowdev.pocket.words.WordList
import com.rainbowdev.pocket.words.WordsLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The C64's BASIC word list, as WORDS loads it from the family's assets. */
class C64WordListsTest {
    private val file = File("src/main/assets/${C64WordLists.BASIC.asset}")
    private val list = WordList.parse(file.readText())

    private fun line(word: String) = word.fold(WordsLine(), WordsLine::press)

    @Test
    fun theListLoadsWhole() {
        val lines = file.readLines().filter { it.isNotEmpty() }
        assertEquals("every line is a word", lines.size, list.words.size)
        assertEquals("each word once", list.words.size, list.words.map { it.text }.toSet().size)
        for (word in list.words) {
            assertEquals("${word.text} lower case", word.text.lowercase(), word.text)
            assertTrue("${word.text} scored 0–1", word.score in 0.0..1.0)
            assertTrue("${word.text} has no tab or edge space", word.text == word.text.trim() && '\t' !in word.text)
        }
    }

    @Test
    fun theC64CanTypeEveryWord() {
        val paste = TestRoms.keyboardIn(C64CharacterSet.UPPER_GRAPHICS).paste
        val untypable = list.words.map { it.text }.filter { word -> word.indices.any { paste.read(word, it, switchOn = false) !is PasteRead.Keys } }
        assertEquals(emptyList<String>(), untypable)
    }

    @Test
    fun theDiskCommandsAreFoundByWhatIsTyped() {
        val basic = Predictor(Vocabulary(listOf(LoadedWordList(C64WordLists.BASIC, list))))
        assertEquals(listOf("load\"$\",8", "load\"*\",8,1", "load\"*\",8"), basic.predict(line("load\""), 3))
        assertTrue("sys 64738" in basic.predict(line("sys"), 3))
    }
}
