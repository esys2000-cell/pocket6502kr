package com.pocket6502.words

import com.pocket6502.words.English.line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictorTest {

    private val english = English.list
    private val plain = Predictor(Vocabulary(english))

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
        val vocabulary = Vocabulary(english, seen = listOf("scarab", "frobozz", "lantern"), saved = listOf("zork"))
        val fast = Predictor(vocabulary)
        val slow = Predictor(vocabulary, exhaustive = true)
        for (done in listOf(emptyList(), listOf("take"))) for (max in listOf(1, 3, 8)) {
            assertEquals("after $done, $max", slow.predict(WordsLine(done), max), fast.predict(WordsLine(done), max))
        }
    }

    @Test
    fun nearWordsAreSuggestedEvenWhenNotEnglish() {
        val near = Predictor(Vocabulary(english, seen = listOf("frobozz", "scarab")))
        assertFalse("frobozz" in english)
        assertTrue("frobozz" in near.predict(line("fro"), 3))
        // An English word on the screen comes sooner than it would.
        assertTrue(presses(near, "scarab", listOf("take"))!! < presses(plain, "scarab", listOf("take"))!!)
    }

    @Test
    fun hiddenWordsAreNotNear() {
        val p = Predictor(Vocabulary(english, seen = listOf("frobozz"), hidden = setOf("frobozz")))
        assertFalse("frobozz" in p.predict(line("fro"), 8))
    }

    @Test
    fun noWordsForLettersNoWordStartsWithOrForDigits() {
        assertTrue(plain.predict(line("xyzzy"), 8).isEmpty())
        assertTrue(plain.predict(line("555", listOf("dial")), 8).isEmpty())
        assertTrue(plain.predict(line("pr#"), 8).isEmpty())
    }
}
