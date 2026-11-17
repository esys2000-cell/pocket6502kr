package com.pocket6502.apple

import com.rainbowdev.pocket.words.BuiltInWordList
import com.rainbowdev.pocket.words.LoadedWordList
import com.rainbowdev.pocket.words.Predictor
import com.rainbowdev.pocket.words.Vocabulary
import com.rainbowdev.pocket.words.WordList
import com.rainbowdev.pocket.words.WordsLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Pocket6502's command word lists, as WORDS loads them from the app's assets. */
class AppleWordListsTest {

    private fun load(id: BuiltInWordList) = WordList.parse(File("src/main/assets/${id.asset}").readText())

    private fun line(word: String) = word.fold(WordsLine(), WordsLine::press)

    @Test
    fun everyCommandListLoadsWhole() {
        for (id in AppleWordLists.ALL) {
            val lines = File("src/main/assets/${id.asset}").readLines().filter { it.isNotEmpty() }
            val list = load(id)
            assertEquals("$id: every line is a word", lines.size, list.words.size)
            assertEquals("$id: each word once", list.words.size, list.words.map { it.text }.toSet().size)
            for (word in list.words) {
                assertEquals("$id: ${word.text} lower case", word.text.lowercase(), word.text)
                assertTrue("$id: ${word.text} scored 0–1", word.score in 0.0..1.0)
                assertTrue("$id: ${word.text} has no tab or edge space", word.text == word.text.trim() && '\t' !in word.text)
            }
        }
    }

    @Test
    fun applesoftsEntriesWithSymbolsAreFoundByWhatIsTyped() {
        val basic = Predictor(Vocabulary(listOf(LoadedWordList(AppleWordLists.APPLESOFT, load(AppleWordLists.APPLESOFT)))))
        assertEquals(listOf("pr#6", "pr#3", "pr#1"), basic.predict(line("pr#"), 3))
        assertTrue("call -151" in basic.predict(line("cal"), 3))
        assertEquals(listOf("hcolor="), basic.predict(line("hc"), 3))
        // The Monitor's boot command, beside CALL -151 that gets you there.
        assertEquals(listOf("c600g"), basic.predict(line("c6"), 3))
    }
}
