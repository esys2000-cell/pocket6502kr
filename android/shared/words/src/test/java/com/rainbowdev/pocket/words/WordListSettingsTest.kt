package com.rainbowdev.pocket.words

import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.words.BuiltInWordList.Companion.ENGLISH
import com.rainbowdev.pocket.words.OrbWordLists.ASSEMBLER
import com.rainbowdev.pocket.words.OrbWordLists.BASIC
import com.rainbowdev.pocket.words.OrbWordLists.DOS
import org.junit.Assert.assertEquals
import org.junit.Test

class WordListSettingsTest {

    private class FakeStore : WordListsStore {
        val kept = HashMap<KeyboardLayout, String>()
        override fun wordLists(keyboard: KeyboardLayout) = kept[keyboard]
        override fun setWordLists(keyboard: KeyboardLayout, lists: String) { kept[keyboard] = lists }
    }

    private val store = FakeStore()
    private val words = WordsInput()
    private val catalog = WordListCatalog(OrbWordLists.ALL)
    private val settings = WordListSettings(store, words) { catalog }
    private val first = OrbKeyboard.entries.first()
    private val other = OrbKeyboard.entries.last()

    private fun lists(vararg on: BuiltInWordList) = WordListChoice(on.toSet())

    /** As the store keeps [on]: in the book's order. */
    private fun kept(vararg on: BuiltInWordList) = catalog.lists.filter { it in on }.joinToString(",") { it.key }

    /** [other]'s machines have only BASIC: a list of [first]'s, kept or saved for [other], is dropped. */
    @Test
    fun aKeyboardsBookHasOnlyItsMachinesLists() {
        val basicOnly = WordListCatalog(listOf(BASIC))
        val perKeyboard = WordListSettings(store, words) { if (it == other) basicOnly else catalog }
        assertEquals(listOf(ENGLISH, BASIC), perKeyboard.lists(other))
        store.kept[other] = kept(ENGLISH, DOS)
        perKeyboard.showKeyboard(other)
        assertEquals(lists(ENGLISH), words.lists)
        perKeyboard.restore(kept(BASIC, ASSEMBLER), other)
        assertEquals(lists(BASIC), words.lists)
        assertEquals("orb_basic", store.kept[other])
    }

    @Test
    fun aKeyboardWithNothingChosenHasEnglishOnly() {
        settings.showKeyboard(first)
        assertEquals(WordListChoice.DEFAULT, words.lists)
    }

    @Test
    fun eachKeyboardKeepsItsOwnLists() {
        store.kept[other] = kept(ASSEMBLER)
        settings.showKeyboard(first)
        settings.toggle(BASIC)
        assertEquals(kept(ENGLISH, BASIC), store.kept[first])
        settings.showKeyboard(other)
        assertEquals(lists(ASSEMBLER), words.lists)
        settings.showKeyboard(first)
        assertEquals(lists(ENGLISH, BASIC), words.lists)
    }

    @Test
    fun englishCanBeSwitchedOffLikeAnyList() {
        settings.showKeyboard(first)
        settings.toggle(ENGLISH)
        assertEquals(lists(), words.lists)
        assertEquals(kept(), store.kept[first])
    }

    @Test
    fun nothingIsSwitchedBeforeAKeyboardIsShown() {
        settings.toggle(DOS)
        assertEquals(WordListChoice.DEFAULT, words.lists)
        assertEquals(emptyMap<KeyboardLayout, String>(), store.kept)
    }

    @Test
    fun aSaveStateOfThisKeyboardShowsItsListsAtOnce() {
        settings.showKeyboard(first)
        settings.restore(kept(DOS), first)
        assertEquals(lists(DOS), words.lists)
        assertEquals(kept(DOS), store.kept[first])
    }

    @Test
    fun aSaveStateOfAnotherKeyboardShowsItsListsOnceTheMachineChanges() {
        settings.showKeyboard(first)
        settings.restore(kept(ASSEMBLER), other)
        assertEquals("not this keyboard's", WordListChoice.DEFAULT, words.lists)
        settings.showKeyboard(other)
        assertEquals(lists(ASSEMBLER), words.lists)
    }

    @Test
    fun theChoiceIsSavedAsKeysAndUnknownOnesAreSkipped() {
        assertEquals("english,orb_basic", catalog.parse("orb_basic,english").serialize())
        assertEquals("english,orb_basic", catalog.toggled(lists(BASIC), ENGLISH).serialize())
        assertEquals("", lists().serialize())
        assertEquals(lists(ENGLISH, DOS), catalog.parse("orb_dos,gone,english"))
        assertEquals(lists(), catalog.parse(""))
        for (choice in listOf(lists(), lists(ASSEMBLER), WordListChoice(catalog.lists.toSet()))) {
            assertEquals(choice, catalog.parse(choice.serialize()))
        }
    }
}
