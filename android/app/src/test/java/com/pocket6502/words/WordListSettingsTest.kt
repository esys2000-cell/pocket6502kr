package com.pocket6502.words

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.words.BuiltInWordList.APPLESOFT
import com.pocket6502.words.BuiltInWordList.DOS33
import com.pocket6502.words.BuiltInWordList.ENGLISH
import com.pocket6502.words.BuiltInWordList.PRODOS
import org.junit.Assert.assertEquals
import org.junit.Test

class WordListSettingsTest {

    private class FakeStore : WordListsStore {
        val kept = HashMap<AppleKeyboardFamily, WordListChoice>()
        override fun wordLists(family: AppleKeyboardFamily) = kept[family]
        override fun setWordLists(family: AppleKeyboardFamily, choice: WordListChoice) { kept[family] = choice }
    }

    private val store = FakeStore()
    private val words = WordsInput()
    private val settings = WordListSettings(store, words)
    private val ii = AppleKeyboardFamily.entries.first()
    private val other = AppleKeyboardFamily.entries.last()

    private fun lists(vararg on: BuiltInWordList) = WordListChoice(on.toSet())

    @Test
    fun aFamilyWithNothingChosenHasEnglishOnly() {
        settings.showFamily(ii)
        assertEquals(WordListChoice.DEFAULT, words.lists)
    }

    @Test
    fun eachFamilyKeepsItsOwnLists() {
        store.kept[other] = lists(PRODOS)
        settings.showFamily(ii)
        settings.toggle(APPLESOFT)
        assertEquals(lists(ENGLISH, APPLESOFT), store.kept[ii])
        settings.showFamily(other)
        assertEquals(lists(PRODOS), words.lists)
        settings.showFamily(ii)
        assertEquals(lists(ENGLISH, APPLESOFT), words.lists)
    }

    @Test
    fun englishCanBeSwitchedOffLikeAnyList() {
        settings.showFamily(ii)
        settings.toggle(ENGLISH)
        assertEquals(lists(), words.lists)
        assertEquals(lists(), store.kept[ii])
    }

    @Test
    fun nothingIsSwitchedBeforeAFamilyIsShown() {
        settings.toggle(DOS33)
        assertEquals(WordListChoice.DEFAULT, words.lists)
        assertEquals(emptyMap<AppleKeyboardFamily, WordListChoice>(), store.kept)
    }

    @Test
    fun aSaveStateOfThisFamilyShowsItsListsAtOnce() {
        settings.showFamily(ii)
        settings.restore(lists(DOS33), ii)
        assertEquals(lists(DOS33), words.lists)
        assertEquals(lists(DOS33), store.kept[ii])
    }

    @Test
    fun aSaveStateOfAnotherFamilyShowsItsListsOnceTheMachineChanges() {
        settings.showFamily(ii)
        settings.restore(lists(PRODOS), other)
        assertEquals("not this family's", WordListChoice.DEFAULT, words.lists)
        settings.showFamily(other)
        assertEquals(lists(PRODOS), words.lists)
    }

    @Test
    fun theChoiceIsSavedAsKeysAndUnknownOnesAreSkipped() {
        assertEquals("english,applesoft", lists(APPLESOFT, ENGLISH).serialize())
        assertEquals("", lists().serialize())
        assertEquals(lists(ENGLISH, DOS33), WordListChoice.parse("dos33,gone,english"))
        assertEquals(lists(), WordListChoice.parse(""))
        for (choice in listOf(lists(), lists(PRODOS), lists(*BuiltInWordList.entries.toTypedArray()))) {
            assertEquals(choice, WordListChoice.parse(choice.serialize()))
        }
    }
}
