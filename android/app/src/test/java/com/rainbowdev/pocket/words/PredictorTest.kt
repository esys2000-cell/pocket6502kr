package com.rainbowdev.pocket.words

import com.pocket6502.AppleWordLists
import com.pocket6502.AppleWordLists.APPLESOFT
import com.pocket6502.AppleWordLists.DOS33
import com.rainbowdev.pocket.words.BuiltInWordList.Companion.ENGLISH
import com.rainbowdev.pocket.words.TestWordLists.line
import com.rainbowdev.pocket.words.TestWordLists.on
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictorTest {

    private val english = TestWordLists.english
    private val plain = Predictor(Vocabulary(on(ENGLISH)))

    /** Presses until [word] is among the bar's words, or null. */
    private fun presses(p: Predictor, word: String, done: List<String> = emptyList()) =
        (1..word.length).firstOrNull { n -> word in p.predict(line(word.take(n), done), WordsInput.BAR_SIZE) }

    @Test
    fun theEnglishListLoads() {
        assertTrue("${english.words.size} words", english.words.size in 50_000..51_000)
        assertTrue(english.words.all { it.text.matches(Regex("[a-z]+")) })
        assertEquals(english.words.size, english.words.map { it.text }.toSet().size)
        assertTrue("door" in english && "lantern" in english && "northeast" in english)
    }

    @Test
    fun everyCommandListLoadsWhole() {
        for (id in AppleWordLists.ALL) {
            val lines = java.io.File("src/main/assets/${id.asset}").readLines().filter { it.isNotEmpty() }
            val list = TestWordLists[id]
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
    fun everyWordStartingWithTheLettersIsFoundAndNoOther() {
        // The A–Z search finds what checking every word would.
        for (prefix in listOf("l", "lo", "lan", "nort", "zz", "q", "xyzzy")) {
            val slow = english.words.filter { it.text.startsWith(prefix) }.map { it.text }.toSet()
            assertEquals(prefix, slow, english.startingWith(prefix).map { it.text }.toSet())
        }
    }

    @Test
    fun theBarOnlyShowsWordsStartingWithWhatWasTyped() {
        for (typed in listOf("EX", "t", "Lo", "nort")) {
            val words = plain.predict(line(typed), WordsInput.WHEEL_SIZE)
            assertTrue(typed, words.isNotEmpty())
            assertTrue("$typed: $words", words.all { it.startsWith(typed.lowercase()) })
        }
    }

    @Test
    fun theWordAlreadyTypedInFullComesFirst() {
        assertEquals("look", plain.predict(line("look"), 3).first())
        assertEquals("open", plain.predict(line("open", listOf("look")), 3).first())
    }

    @Test
    fun commonCommandsAreInTheBarWithinFewPresses() {
        for (word in listOf("take", "open", "north", "examine", "inventory", "drop", "climb", "look")) {
            val n = presses(plain, word)
            assertTrue("$word reached in $n presses", n != null && n <= 4)
        }
        for (word in listOf("door", "lamp", "sword", "key")) {
            val n = presses(plain, word, listOf("open"))
            assertTrue("open $word: $n presses", n != null && n <= 4)
        }
    }

    @Test
    fun anEmptyLineSuggestsVerbs() {
        val first = plain.predict(WordsLine(), WordsInput.BAR_SIZE)
        assertEquals(3, first.size)
        assertTrue(first.toString(), first.all { english[it]!!.isVerb })
    }

    @Test
    fun stoppingEarlyGivesWhatRankingEveryWordGives() {
        for (lists in listOf(on(ENGLISH), on(ENGLISH, APPLESOFT, DOS33), on(DOS33))) {
            val vocabulary = Vocabulary(lists, seen = listOf("scarab", "frobozz", "lantern", "catalog"), saved = listOf("zork"))
            val fast = Predictor(vocabulary)
            val slow = Predictor(vocabulary, exhaustive = true)
            for (done in listOf(emptyList(), listOf("take"))) for (max in listOf(1, 3, 8)) {
                val what = "${lists.map { it.id }} after $done, $max"
                assertEquals(what, slow.predict(WordsLine(done), max), fast.predict(WordsLine(done), max))
            }
        }
    }

    @Test
    fun nearWordsAreSuggestedEvenWhenNotEnglish() {
        val near = Predictor(Vocabulary(on(ENGLISH), seen = listOf("frobozz", "scarab")))
        assertFalse("frobozz" in english)
        assertTrue("frobozz" in near.predict(line("fro"), 3))
        // An English word on the screen comes sooner than it would.
        assertTrue(presses(near, "scarab", listOf("take"))!! < presses(plain, "scarab", listOf("take"))!!)
    }

    @Test
    fun hiddenWordsAreNotNear() {
        val p = Predictor(Vocabulary(on(ENGLISH), seen = listOf("frobozz"), hidden = setOf("frobozz")))
        assertFalse("frobozz" in p.predict(line("fro"), 8))
    }

    @Test
    fun noWordsForLettersNoWordStartsWithOrForDigits() {
        assertTrue(plain.predict(line("xyzzy"), 8).isEmpty())
        assertTrue(plain.predict(line("555", listOf("dial")), 8).isEmpty())
        assertTrue(plain.predict(line("pr#"), 8).isEmpty())
    }

    @Test
    fun withACommandListOnItsCommandsComeBeforeEnglish() {
        val basic = Predictor(Vocabulary(on(ENGLISH, APPLESOFT)))
        assertEquals(listOf("print", "pr#6", "pr#3"), basic.predict(line("pr"), 3))
        val dos = Predictor(Vocabulary(on(ENGLISH, DOS33)))
        assertEquals("catalog", dos.predict(line("ca"), 3).first())
        // English still fills the bar once the list's words run out.
        assertTrue(dos.predict(line("cat"), 3).containsAll(listOf("catalog", "cat")))
    }

    @Test
    fun entriesWithSymbolsAreFoundByWhatIsTyped() {
        val basic = Predictor(Vocabulary(on(APPLESOFT)))
        assertEquals(listOf("pr#6", "pr#3", "pr#1"), basic.predict(line("pr#"), 3))
        assertTrue("call -151" in basic.predict(line("cal"), 3))
        assertEquals(listOf("hcolor="), basic.predict(line("hc"), 3))
        // The Monitor's boot command, beside CALL -151 that gets you there.
        assertEquals(listOf("c600g"), basic.predict(line("c6"), 3))
    }

    @Test
    fun aWordInTwoListsIsSuggestedOnceAtItsBestRank() {
        // Offered first from the list that ranks it lower: it must still take its better rank.
        val low = LoadedWordList(APPLESOFT, WordList(listOf(Word("zap", "v", 0.1))))
        val high = LoadedWordList(DOS33, WordList(listOf(Word("zap", "v", 0.9), Word("zoo", "v", 0.5))))
        assertEquals(listOf("zap", "zoo"), Predictor(Vocabulary(listOf(low, high))).predict(line("z"), 3))
        val both = Predictor(Vocabulary(on(APPLESOFT, DOS33))).predict(line("ca"), 8)
        assertEquals(both.distinct(), both)
        assertTrue("call" in both)
    }

    @Test
    fun withEnglishOffOnlyTheListsWordsAndNearOnesAreSuggested() {
        val dos = TestWordLists[DOS33]
        val words = Predictor(Vocabulary(on(DOS33), seen = listOf("lamp"))).predict(line("l"), 8)
        assertTrue(words.toString(), words.isNotEmpty() && words.all { it in dos || it == "lamp" })
        assertTrue("lamp" in words)
    }

    @Test
    fun withNoListsOnlyTheScreensWordsAndYoursAreSuggested() {
        val p = Predictor(Vocabulary(emptyList(), seen = listOf("lamp", "lantern"), saved = listOf("frobozz")))
        assertEquals(setOf("lamp", "lantern"), p.predict(line("la"), 8).toSet())
        assertEquals(setOf("lamp", "lantern", "frobozz"), p.predict(WordsLine(), 8).toSet())
    }
}
