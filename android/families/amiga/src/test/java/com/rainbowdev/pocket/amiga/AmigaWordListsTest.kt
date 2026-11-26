package com.rainbowdev.pocket.amiga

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

/** AmigaDOS's word list, as WORDS loads it from the family's assets. */
class AmigaWordListsTest {
    private val file = File("src/main/assets/${AmigaWordLists.AMIGADOS.asset}")
    private val list = WordList.parse(file.readText())
    private val amigaDos = Predictor(Vocabulary(listOf(LoadedWordList(AmigaWordLists.AMIGADOS, list))))

    private fun line(vararg words: String, typing: String = "") =
        typing.fold(WordsLine(done = words.toList()), WordsLine::press)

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
    fun theAmigaCanTypeEveryWord() {
        val paste = AmigaPaste
        val untypable = list.words.map { it.text }.filter { word -> word.indices.any { paste.read(word, it, switchOn = false) !is PasteRead.Keys } }
        assertEquals(emptyList<String>(), untypable)
    }

    @Test
    fun theShellsCommandsComeFromBothWorkbenches() {
        val texts = list.words.map { it.text }.toSet()
        val workbench13 = listOf("endcli", "newcli", "loadwb", "diskdoctor", "setmap", "ff", "remrad", "binddrivers")
        val workbench31 = listOf("newshell", "endshell", "requestchoice", "makelink", "setkeyboard", "multiview", "conclip", "adddatatypes")
        assertEquals("Workbench 1.3's own", emptyList<String>(), workbench13 - texts)
        assertEquals("Workbench 3.1's own", emptyList<String>(), workbench31 - texts)
    }

    @Test
    fun aCommandIsSuggestedFirstAndADiskAfterIt() {
        assertEquals("the commonest command first", "dir", amigaDos.predict(line(), 1).single())
        assertEquals(listOf("dir", "dir df0:", "dir df1:"), amigaDos.predict(line(typing = "di"), 3))
        assertEquals("after a command, the first floppy drive", "df0:", amigaDos.predict(line("copy"), 1).single())
        assertEquals("the startup script first of S:'s files", "s:startup-sequence", amigaDos.predict(line("ed", typing = "s:s"), 1).single())
    }
}
