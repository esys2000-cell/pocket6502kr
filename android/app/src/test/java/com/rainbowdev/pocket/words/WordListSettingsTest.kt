package com.rainbowdev.pocket.words

import com.pocket6502.AppleWordLists
import com.pocket6502.AppleWordLists.APPLESOFT
import com.pocket6502.AppleWordLists.DOS33
import com.pocket6502.AppleWordLists.PRODOS
import com.pocket6502.input.AppleKeyboardFamily
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.words.BuiltInWordList.Companion.ENGLISH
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
    private val catalog = WordListCatalog(AppleWordLists.ALL)
    private val settings = WordListSettings(store, words, catalog)
    private val ii = AppleKeyboardFamily.entries.first()
    private val other = AppleKeyboardFamily.entries.last()

    private fun lists(vararg on: BuiltInWordList) = WordListChoice(on.toSet())

    /** As the store keeps [on]: in the book's order. */
    private fun kept(vararg on: BuiltInWordList) = catalog.lists.filter { it in on }.joinToString(",") { it.key }

    @Test
    fun aKeyboardWithNothingChosenHasEnglishOnly() {
        settings.showKeyboard(ii)
        assertEquals(WordListChoice.DEFAULT, words.lists)
    }

    @Test
    fun eachKeyboardKeepsItsOwnLists() {
        store.kept[other] = kept(PRODOS)
        settings.showKeyboard(ii)
        settings.toggle(APPLESOFT)
        assertEquals(kept(ENGLISH, APPLESOFT), store.kept[ii])
        settings.showKeyboard(other)
        assertEquals(lists(PRODOS), words.lists)
        settings.showKeyboard(ii)
        assertEquals(lists(ENGLISH, APPLESOFT), words.lists)
    }

    @Test
    fun englishCanBeSwitchedOffLikeAnyList() {
        settings.showKeyboard(ii)
        settings.toggle(ENGLISH)
        assertEquals(lists(), words.lists)
        assertEquals(kept(), store.kept[ii])
    }

    @Test
    fun nothingIsSwitchedBeforeAKeyboardIsShown() {
        settings.toggle(DOS33)
        assertEquals(WordListChoice.DEFAULT, words.lists)
        assertEquals(emptyMap<KeyboardLayout, String>(), store.kept)
    }

    @Test
    fun aSaveStateOfThisKeyboardShowsItsListsAtOnce() {
        settings.showKeyboard(ii)
        settings.restore(kept(DOS33), ii)
        assertEquals(lists(DOS33), words.lists)
        assertEquals(kept(DOS33), store.kept[ii])
    }

    @Test
    fun aSaveStateOfAnotherKeyboardShowsItsListsOnceTheMachineChanges() {
        settings.showKeyboard(ii)
        settings.restore(kept(PRODOS), other)
        assertEquals("not this keyboard's", WordListChoice.DEFAULT, words.lists)
        settings.showKeyboard(other)
        assertEquals(lists(PRODOS), words.lists)
    }

    @Test
    fun theChoiceIsSavedAsKeysAndUnknownOnesAreSkipped() {
        assertEquals("english,applesoft", catalog.parse("applesoft,english").serialize())
        assertEquals("english,applesoft", catalog.toggled(lists(APPLESOFT), ENGLISH).serialize())
        assertEquals("", lists().serialize())
        assertEquals(lists(ENGLISH, DOS33), catalog.parse("dos33,gone,english"))
        assertEquals(lists(), catalog.parse(""))
        for (choice in listOf(lists(), lists(PRODOS), WordListChoice(catalog.lists.toSet()))) {
            assertEquals(choice, catalog.parse(choice.serialize()))
        }
    }
}
