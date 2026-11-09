package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** INPUT → WORDS' hints: which comes up when ([HintCatalog], [HintRules]). */
class WordsHintsTest {
    private val strips = setOf(HintTarget.LEFT_STRIP, HintTarget.RIGHT_STRIP, HintTarget.VIEWPORT)
    private val typing = HintSignals(front = HintLayer.GAME, running = true, wordsTyping = true)
    private val wordsKeys = FakeHintTexts.SHARED.map { it.id.key }.filter { it.startsWith("words_") }.toSet()

    /** The WORDS hint due, with every other hint already seen. */
    private fun next(signals: HintSignals, onScreen: Set<HintTarget> = strips, seen: Set<HintId> = emptySet()): HintId? {
        val others = FakeHintTexts.SHARED.map { it.id.key }.toSet() - wordsKeys
        return HintRules.next(signals, onScreen, others + seen.map { it.key }, FakeHintTexts.SHARED)?.id
    }

    @Test
    fun noneBeforeTheMachineRuns() {
        assertNull(next(typing.copy(wordsTyping = false, wordsLineEmpty = true, wordsOnScreen = true)))
    }

    @Test
    fun theKeysFirstOnAnEmptyLine() {
        assertEquals(HintId.WORDS_KEYS, next(typing.copy(wordsLineEmpty = true, wordsOnScreen = true)))
    }

    @Test
    fun thenEachAsItsMomentComes() {
        val seen = mutableSetOf(HintId.WORDS_KEYS)
        assertEquals(HintId.WORDS_BAR_WORDS, next(typing, strips + HintTarget.WORDS_SUGGESTION, seen))
        seen += HintId.WORDS_BAR_WORDS
        assertEquals(HintId.WORDS_TAP_SCREEN, next(typing.copy(wordsOnScreen = true), seen = seen))
        seen += HintId.WORDS_TAP_SCREEN
        assertEquals(HintId.WORDS_WHEEL, next(typing, strips + HintTarget.WORDS_WHEEL_BUTTON, seen))
        assertEquals(HintId.WORDS_YOUR_WORD, next(typing.copy(wordsLineEmpty = true), strips + HintTarget.WORDS_SAVED_WORD, seen))
        seen += HintId.WORDS_YOUR_WORD
        assertEquals(HintId.WORDS_LAYER_KEY, next(typing, strips + HintTarget.LAYER_KEY, seen))
        seen += HintId.WORDS_LAYER_KEY
        assertEquals(HintId.WORDS_LISTS, next(typing, strips + HintTarget.WORDS_LISTS_BUTTON, seen))
    }

    @Test
    fun theWordListsComeLastThoughTheBookIsAlwaysThere() {
        // The book shows whenever WORDS does: typing and the layer key are taught first.
        val book = strips + HintTarget.WORDS_LISTS_BUTTON
        assertEquals(HintId.WORDS_KEYS, next(typing.copy(wordsLineEmpty = true), book))
        assertEquals(HintId.WORDS_LAYER_KEY, next(typing, book + HintTarget.LAYER_KEY, setOf(HintId.WORDS_KEYS)))
    }

    @Test
    fun theLayerKeyComesAfterTheWordHints() {
        // With the word hints still to come, they go first: the layer key is for later.
        val seen = setOf(HintId.WORDS_KEYS)
        assertEquals(
            HintId.WORDS_BAR_WORDS,
            next(typing, strips + HintTarget.WORDS_SUGGESTION + HintTarget.LAYER_KEY, seen)
        )
    }

    @Test
    fun theWheelHintWaitsForTyping() {
        val seen = setOf(HintId.WORDS_KEYS)
        assertNull(next(typing.copy(wordsLineEmpty = true), strips + HintTarget.WORDS_WHEEL_BUTTON, seen))
    }

    @Test
    fun theBarWordsHintWaitsForATap() {
        // An empty line's words aren't yet "the words that fit your taps".
        val seen = setOf(HintId.WORDS_KEYS)
        assertNull(next(typing.copy(wordsLineEmpty = true), strips + HintTarget.WORDS_SUGGESTION, seen))
    }
}
