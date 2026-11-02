package com.pocket6502.words

import com.pocket6502.input.strips.LEFT_DIGITS
import com.pocket6502.input.strips.LEFT_LETTERS
import com.pocket6502.input.strips.RIGHT_DIGITS
import com.pocket6502.input.strips.RIGHT_LETTERS
import com.pocket6502.input.strips.StripLayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordsInputTest {

    /** A running game, the picture free for WORDS. */
    private fun words() = WordsInput(English.list).apply { useMachine(running = true, pictureFree = true) }

    /** Taps the keys of [text], one character each. */
    private fun WordsInput.type(text: String) = text.forEach(::press)

    /** Picks each word of [command] then RETURN. */
    private fun WordsInput.sendWords(command: String): String? {
        command.split(' ').forEach(::pick)
        return send()
    }

    @Test
    fun nothingHappensWhileTheListLoads() {
        val loading = WordsInput()
        loading.useMachine(running = true, pictureFree = true)
        loading.press('A')
        assertEquals(WordsLine(), loading.line)
        assertNull(loading.predicted)
        assertNull(loading.send())
    }

    @Test
    fun predictsOnceTheListLoadsLater() {
        // As on the phone: made empty, the list arrives after (WordsSession).
        val words = WordsInput()
        words.useMachine(running = true, pictureFree = true)
        words.useUserWords(UserWords())
        words.useEnglish(English.list)
        words.type("lan")
        assertTrue(words.predicted.toString(), "land" in words.suggestions)
    }

    @Test
    fun spaceAndReturnTypeExactlyWhatWasTapped() {
        val words = words()
        words.type("ex")
        words.space()
        assertEquals(listOf("ex"), words.line.done)
        words.type("lan")
        assertEquals("ex lan", words.send())
        assertEquals(WordsLine(), words.line)
    }

    @Test
    fun spaceWithNothingTypedDoesNothing() {
        val words = words()
        words.space()
        assertEquals(WordsLine(), words.line)
    }

    @Test
    fun theWheelShowsTheBarsWordsThenMore() {
        val words = words()
        words.type("t")
        assertTrue(words.wheelWords.isEmpty())   // closed
        words.toggleWheel()
        assertEquals(WordsInput.WHEEL_SIZE, words.wheelWords.size)
        assertEquals(words.suggestions, words.wheelWords.take(WordsInput.BAR_SIZE))
        // It follows the keys.
        val before = words.wheelWords
        words.type("a")
        assertTrue(words.wheelOpen)
        assertTrue(before != words.wheelWords)
    }

    @Test
    fun nothingTypesBeforeTheMachineRuns() {
        val words = WordsInput(English.list)
        words.type("look")
        words.pick("look")
        words.nextLayer()
        words.forget("look")
        assertEquals(WordsLine(), words.line)
        assertEquals(StripLayer.LETTERS, words.layer)
        assertNull(words.send())
    }

    @Test
    fun sendingSaysACommandWasSent() {
        val words = words()
        assertFalse(words.sentAny)
        words.sendWords("look")
        assertTrue(words.sentAny)
    }

    @Test
    fun theLayerKeyGoesLettersDigitsKeysAndBack() {
        val words = words()
        assertEquals(StripLayer.LETTERS, words.layer)
        words.nextLayer()
        assertEquals(StripLayer.DIGITS, words.layer)
        words.nextLayer()
        assertEquals(StripLayer.KEYS, words.layer)
        words.nextLayer()
        assertEquals(StripLayer.LETTERS, words.layer)
    }

    @Test
    fun everyCharacterTheAppleTypesIsOnALayer() {
        val layers = StripLayer.entries.flatMap { wordsKeys(it, left = true) + wordsKeys(it, left = false) }
        val missing = ('!'..'~').filter { it.toString() !in layers && !it.isLowerCase() }
        assertTrue("missing: $missing", missing.isEmpty())
    }

    @Test
    fun everyLayerIsFifteenValidKeysAStrip() {
        for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            val keys = wordsKeys(layer, left)
            assertEquals("$layer left=$left", 15, keys.size)
            assertTrue("$layer: $keys", keys.all { com.pocket6502.input.KeyActionRegistry.isValid(it) })
        }
    }

    @Test
    fun capsIsOnTheKeysLayer() {
        assertTrue("CAPS" in wordsKeys(StripLayer.KEYS, left = true))
    }

    @Test
    fun theDigitsLayerHoldsEveryDigitAndSymbolOnce() {
        val keys = LEFT_DIGITS + RIGHT_DIGITS
        assertEquals(30, keys.length)
        assertEquals(keys.length, keys.toSet().size)
        assertTrue(('0'..'9').all { it in keys })
        // Every symbol the old symbols layer had, so nothing BASIC or DOS needs went away.
        assertTrue("\"$:;()<>=+-*/^?#.,".all { it in keys })
    }

    @Test
    fun symbolsTypeWhatBasicAndDosNeed() {
        val words = words()
        for (command in listOf("pr#6", "call -151", "10 print \"hi\";a$", "if x<>1 then ?\"no\":end", "2^8*(3+4)/2=0")) {
            command.split(' ').forEach { part ->
                words.type(part)
                words.space()
            }
            assertEquals(command, words.send())
        }
    }

    @Test
    fun aSymbolIsNeverKeptAsAWordOfYours() {
        val words = words()
        words.type("pr#6")
        words.send()
        assertTrue(words.userWords.saved.isEmpty())
    }

    @Test
    fun theLettersLayerHasEveryLetterOnce() {
        val letters = (LEFT_LETTERS + RIGHT_LETTERS).filter { it.isLetter() }
        assertEquals(('A'..'Z').joinToString(""), letters)
        assertTrue(LEFT_LETTERS.filter { it.isLetter() }.all { it <= 'M' })
    }

    @Test
    fun exactLettersSuggestTheWordsTheyStartAndSpaceKeepsThem() {
        val words = words()
        words.type("LO")
        assertTrue(words.suggestions.isNotEmpty())
        assertTrue(words.suggestions.all { it.startsWith("lo") })
        assertTrue("look" in words.suggestions)
        words.space()
        assertEquals("lo", words.send())
    }

    @Test
    fun typedLettersAndPickedWordsAreOneCase() {
        val words = words()
        words.type("TAKE")
        words.space()
        words.pick("lamp")
        assertEquals("take lamp", words.send())
    }

    @Test
    fun aSuggestionFinishesTheWord() {
        val words = words()
        words.type("EX")
        words.pick(words.suggestions.first())
        assertEquals(listOf("exit"), words.line.done)
    }

    @Test
    fun theMachineStoppingClearsTheLine() {
        val words = words()
        words.pick("look")
        words.type("at")
        words.useMachine(running = false, pictureFree = true)
        assertEquals(WordsLine(), words.line)
        assertFalse(words.running)
    }

    @Test
    fun theWheelIsOnlyThereWhileThePictureIsFree() {
        // Running under the paste bar: words type, but no wheel button, no wheel.
        val words = WordsInput(English.list)
        words.useMachine(running = true, pictureFree = false)
        words.type("t")
        assertFalse(words.wheelAvailable)
        words.toggleWheel()
        assertFalse(words.wheelOpen)
        // The picture free: it opens; covered again, it closes.
        words.useMachine(running = true, pictureFree = true)
        assertTrue(words.wheelAvailable)
        words.toggleWheel()
        assertTrue(words.wheelOpen)
        words.useMachine(running = true, pictureFree = false)
        assertFalse(words.wheelOpen)
        assertTrue(words.wheelWords.isEmpty())
    }

    @Test
    fun theWheelClosesWhenAWordGoesIn() {
        for (finish in listOf<(WordsInput) -> Unit>({ it.pick(it.wheelWords.last()) }, { it.space() }, { it.send() })) {
            val words = words()
            words.type("l")
            words.toggleWheel()
            finish(words)
            assertFalse(words.wheelOpen)
        }
    }

    @Test
    fun theWheelClosesWhenNoWordFitsAndStaysClosed() {
        val words = words()
        words.type("x")
        words.toggleWheel()
        assertTrue(words.wheelOpen)
        words.type("yzzy")
        assertTrue(words.suggestions.isEmpty())
        assertFalse(words.wheelOpen)
        repeat(4) { words.delete() }
        assertFalse(words.wheelOpen)
    }

    @Test
    fun aWordIsSavedTheFirstTimeItIsSentAndSuggested() {
        val words = words()
        assertEquals("say frobozz", words.sendWords("say frobozz"))
        assertTrue(words.isSaved("frobozz"))
        assertFalse("English words are never saved", words.isSaved("say"))
        words.type("fro")
        assertTrue("frobozz" in words.suggestions)
    }

    @Test
    fun aFlickedWordStaysAwayEvenFromTheScreenUntilSentAgain() {
        val words = words()
        words.sendWords("say frobozz")
        words.seeScreen(listOf("say", "frobozz"))   // the game echoes the command
        words.forget("frobozz")
        words.type("fro")
        assertFalse("frobozz" in words.suggestions)
        words.clear()
        words.sendWords("say frobozz")
        words.type("fro")
        assertTrue("frobozz" in words.suggestions)
    }

    @Test
    fun screenWordsAreKeptNewestFirst() {
        val words = words()
        words.seeScreen(listOf("lamp", "door"))
        words.seeScreen(listOf("scarab", "door"))
        assertEquals(listOf("scarab", "door", "lamp"), words.screenWords)
    }

    @Test
    fun theLineStopsAtTheLongestTheAppleTakes() {
        val words = words()
        repeat(21) { words.pick("toothpaste") }   // 230 characters
        words.type("x".repeat(20))                 // " xxx…": only 8 more fit
        assertEquals(WordsInput.MAX_LENGTH, words.length)
        val full = words.line
        words.type("x")
        assertEquals("full: a press changes nothing", full, words.line)
        words.delete()
        assertEquals("deleting still works", WordsInput.MAX_LENGTH - 1, words.length)
        assertEquals(WordsInput.MAX_LENGTH - 1, words.send()!!.length)
    }
}
