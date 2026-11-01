package com.pocket6502.words

import com.pocket6502.words.English.keys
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
        (1..word.length).firstOrNull { n -> word in p.predict(line(word.take(n), done), WordsInput.BAR_SIZE).words }

    @Test
    fun theEnglishListLoads() {
        assertTrue("${english.words.size} words", english.words.size in 50_000..51_000)
        assertTrue(english.words.all { it.text.matches(Regex("[a-z]+")) })
        assertEquals(english.words.size, english.words.map { it.text }.toSet().size)
        assertTrue("door" in english && "lantern" in english && "northeast" in english)
    }

    @Test
    fun spaceTypesTheFirstWordShown() {
        // Was a bug: EX showed EXIT first but SPACE typed EXECUTIVE.
        for (word in listOf("ex", "t", "l", "o", "lan", "tak", "g", "nort")) {
            for (done in listOf(emptyList(), listOf("take"))) {
                val p = plain.predict(line(word, done), WordsInput.WHEEL_SIZE)
                assertEquals("'$word' after $done", p.words.first(), p.spelled)
            }
        }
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
        val first = plain.predict(WordsLine(), WordsInput.BAR_SIZE).words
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
        assertTrue("frobozz" in near.predict(line("fro"), 3).words)
        // An English word on the screen comes sooner than it would.
        assertTrue(presses(near, "scarab", listOf("take"))!! < presses(plain, "scarab", listOf("take"))!!)
    }

    @Test
    fun hiddenWordsAreNotNear() {
        val p = Predictor(Vocabulary(english, seen = listOf("frobozz"), hidden = setOf("frobozz")))
        assertFalse("frobozz" in p.predict(line("fro"), 8).words)
    }

    @Test
    fun noMatchSpellsLetterByLetter() {
        // XYZZY is not English: no words, its likeliest letters instead.
        val p = plain.predict(line("xyzzy"), 8)
        assertTrue(p.byLetter)
        assertTrue(p.words.isEmpty())
        assertEquals(5, p.spelled.length)
        assertEquals(Keypad.code("xyzzy"), Keypad.code(p.spelled))
    }

    @Test
    fun exactKeysAreTypedAsIs() {
        val digits = WordsLine(listOf("dial"), "555".map { WordKey.Exact(it) })
        assertEquals("555", plain.predict(digits, 3).spelled)
        assertEquals("dial 555", digits.command("555"))
    }

    @Test
    fun nextCyclesTheLastLetterOnItsKey() {
        var line = line("xyzz")
        val before = plain.predict(line, 8).spelled
        line = plain.next(line, before)
        val after = plain.predict(line, 8).spelled
        assertTrue(line.byLetter)
        assertEquals(before.dropLast(1), after.dropLast(1))
        assertTrue("$before -> $after", before.last() != after.last() && after.last() in "wxyz")
        // Round the 4 letters of WXYZ and back.
        repeat(3) { line = plain.next(line, plain.predict(line, 8).spelled) }
        assertEquals(before, plain.predict(line, 8).spelled)
    }

    @Test
    fun nextCanSpellAnyWord() {
        var line = WordsLine()
        for (c in "zork") {
            line = line.press(keys(c.toString()).single())
            var tries = 0
            while (plain.predict(line, 8).spelled.last() != c && tries++ < 4) line = plain.next(line, plain.predict(line, 8).spelled)
        }
        assertEquals("zork", plain.predict(line, 8).spelled)
    }

    @Test
    fun lettersAreGuessedFromEnglish() {
        assertEquals('t', english.letters.ranked("", Keypad.groupOf('t')).first())
        assertEquals('h', english.letters.ranked("t", Keypad.groupOf('h')).first())
    }
}
