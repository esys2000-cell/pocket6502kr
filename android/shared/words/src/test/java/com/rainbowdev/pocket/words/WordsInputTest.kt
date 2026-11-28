package com.rainbowdev.pocket.words

import com.rainbowdev.pocket.core.LEFT_DIGITS
import com.rainbowdev.pocket.core.LEFT_LETTERS
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.RIGHT_DIGITS
import com.rainbowdev.pocket.core.RIGHT_LETTERS
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.has
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordsInputTest {

    /** Everything loaded, as [WordsSession] leaves it: your words and the [lists] that are on. */
    private fun loaded(lists: WordListChoice = WordListChoice.DEFAULT) = WordsInput().apply {
        useUserWords(UserWords())
        useLists(lists)
        lists.on.forEach { useList(it, TestWordLists[it]) }
    }

    /** A running game, the picture free for WORDS. */
    private fun words(lists: WordListChoice = WordListChoice.DEFAULT) =
        loaded(lists).apply { useMachine(running = true, pictureFree = true) }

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
        assertEquals(setOf(BuiltInWordList.ENGLISH), words.missingLists)
        words.useList(BuiltInWordList.ENGLISH, TestWordLists.english)
        assertTrue(words.missingLists.isEmpty())
        words.type("lan")
        assertTrue(words.predicted.toString(), "land" in words.suggestions)
    }

    @Test
    fun nothingIsPredictedUntilEveryListThatsOnHasLoaded() {
        val words = WordsInput()
        words.useMachine(running = true, pictureFree = true)
        words.useUserWords(UserWords())
        words.useLists(WordListChoice(setOf(BuiltInWordList.ENGLISH, OrbWordLists.DOS)))
        words.useList(BuiltInWordList.ENGLISH, TestWordLists.english)
        assertEquals(setOf(OrbWordLists.DOS), words.missingLists)
        assertNull(words.predicted)
        words.useList(OrbWordLists.DOS, TestWordLists[OrbWordLists.DOS])
        words.type("ca")
        assertEquals("catalog", words.suggestions.first())
    }

    @Test
    fun aListSwitchedOffIsLetGoAndALateLoadOfItIsDropped() {
        val words = loaded(WordListChoice(setOf(BuiltInWordList.ENGLISH, OrbWordLists.DOS)))
        words.useLists(WordListChoice.DEFAULT)
        words.useList(OrbWordLists.DOS, TestWordLists[OrbWordLists.DOS])
        words.useLists(WordListChoice(setOf(BuiltInWordList.ENGLISH, OrbWordLists.DOS)))
        assertEquals("loaded again when switched back on", setOf(OrbWordLists.DOS), words.missingLists)
    }

    @Test
    fun withNoListsOnTheScreensWordsAreStillSuggested() {
        val words = words(WordListChoice(emptySet()))
        assertTrue(words.missingLists.isEmpty())
        words.seeScreen(listOf("lamp"))
        words.type("la")
        assertEquals(listOf("lamp"), words.suggestions)
    }

    @Test
    fun yourWordsAreLearntAgainstTheListsThatAreOn() {
        // With only the DOS list on, English words are new; DOS's aren't.
        val dosOnly = words(WordListChoice(setOf(OrbWordLists.DOS)))
        dosOnly.sendWords("take lamp")
        assertEquals(setOf("take", "lamp"), dosOnly.userWords!!.saved)
        dosOnly.sendWords("catalog")
        assertFalse(dosOnly.isSaved("catalog"))
        // With English on as well, neither is.
        val both = words(WordListChoice(setOf(BuiltInWordList.ENGLISH, OrbWordLists.DOS)))
        both.sendWords("take catalog")
        assertTrue(both.userWords!!.saved.isEmpty())
    }

    @Test
    fun nothingTypesBeforeYourWordsLoad() {
        val words = WordsInput()
        words.useMachine(running = true, pictureFree = true)
        words.useList(BuiltInWordList.ENGLISH, TestWordLists.english)
        words.type("look")
        assertEquals(WordsLine(), words.line)
        assertNull(words.send())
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
        val words = loaded()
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

    /** The Orb's keys, as WORDS shows them. */
    private val ORB = OrbKeyboard.FULL.keys

    @Test
    fun everyPrintableCharacterIsOnALayer() {
        for (letters in LetterLayout.entries) {
            val layers = StripLayer.entries.flatMap { wordsKeys(it, left = true, letters, ORB) + wordsKeys(it, left = false, letters, ORB) }
            val missing = ('!'..'~').filter { it.toString() !in layers && !it.isLowerCase() }
            assertTrue("$letters missing: $missing", missing.isEmpty())
        }
    }

    @Test
    fun everyLayerIsFifteenValidKeysAStrip() {
        for (letters in LetterLayout.entries) for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            val keys = wordsKeys(layer, left, letters, ORB)
            assertEquals("$letters $layer left=$left", 15, keys.size)
            assertTrue("$layer: $keys", keys.all { OrbKeyboard.FULL.has(it) })
        }
    }

    @Test
    fun capsIsOnTheKeysLayer() {
        assertTrue("CAPS" in wordsKeys(StripLayer.KEYS, left = true, LetterLayout.ALPHABET, ORB))
    }

    @Test
    fun theKeysAndDigitsAreSplitsCellForCell() {
        for (letters in LetterLayout.entries) for (layer in listOf(StripLayer.DIGITS, StripLayer.KEYS)) for (left in listOf(true, false)) {
            assertEquals("WORDS's $layer is SPLIT's, so a key is where the other mode has it",
                ORB.split(layer, left, letters), wordsKeys(layer, left, letters, ORB))
        }
    }

    @Test
    fun theKeysLayerHasTheArrows() {
        val keys = wordsKeys(StripLayer.KEYS, left = true, LetterLayout.ALPHABET, ORB)
        assertTrue("the arrows are there to press, as in SPLIT: $keys", keys.containsAll(listOf("↑", "←", "↓", "→")))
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
        assertTrue(words.userWords!!.saved.isEmpty())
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
        val words = loaded()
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
    fun theLineStopsAtTheLongestTheMachineTakes() {
        val words = words()
        words.useLineLength(LONG_LINE)
        repeat(21) { words.pick("toothpaste") }   // 230 characters
        words.type("x".repeat(20))                 // " xxx…": only 8 more fit
        assertEquals(LONG_LINE, words.length)
        val full = words.line
        words.type("x")
        assertEquals("full: a press changes nothing", full, words.line)
        words.delete()
        assertEquals("deleting still works", LONG_LINE - 1, words.length)
        assertEquals(LONG_LINE - 1, words.send()!!.length)
    }

    @Test
    fun aShorterLineLengthShortensTheLine() {
        val words = words()
        words.useLineLength(SHORT_LINE)
        words.type("x".repeat(SHORT_LINE + 5))
        assertEquals(SHORT_LINE, words.length)
    }

    private companion object {
        /** A family's line input: its keyboard's longest line. */
        const val LONG_LINE = 239
        const val SHORT_LINE = 80
    }
}
