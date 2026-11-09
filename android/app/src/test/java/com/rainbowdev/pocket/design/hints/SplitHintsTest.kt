package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** INPUT → SPLIT's hints: which comes up when ([HintCatalog], [HintRules]). */
class SplitHintsTest {
    private val strips = setOf(HintTarget.LEFT_STRIP, HintTarget.RIGHT_STRIP, HintTarget.VIEWPORT, HintTarget.LAYER_KEY)
    private val split = HintSignals(front = HintLayer.GAME, running = true, splitMode = true)
    private val splitKeys = setOf(HintId.SPLIT_KEYS, HintId.SPLIT_LAYER_KEY).map { it.key }.toSet()

    /** The SPLIT hint due, with every other hint already seen. */
    private fun next(signals: HintSignals, seen: Set<HintId> = emptySet()): HintId? {
        val others = FakeHintTexts.SHARED.map { it.id.key }.toSet() - splitKeys
        return HintRules.next(signals, strips, others + seen.map { it.key }, FakeHintTexts.SHARED)?.id
    }

    @Test
    fun theKeysFirstThenTheLayerKey() {
        assertEquals(HintId.SPLIT_KEYS, next(split))
        assertEquals(HintId.SPLIT_LAYER_KEY, next(split, seen = setOf(HintId.SPLIT_KEYS)))
        assertNull(next(split, seen = setOf(HintId.SPLIT_KEYS, HintId.SPLIT_LAYER_KEY)))
    }

    @Test
    fun noneOutsideSplit() {
        assertNull(next(split.copy(splitMode = false)))
    }
}
