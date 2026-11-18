package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** HOLD TO LOCK: when a modifier tapped for key after key comes up ([HintCatalog], [HintRules]). */
class HoldToLockHintTest {
    private val shown = setOf(HintTarget.WAITING_MODIFIER)
    private val game = HintSignals(front = HintLayer.GAME, running = true)

    /** The hint due on [shown] with [signals], every other hint already seen. */
    private fun next(signals: HintSignals, targets: Set<HintTarget> = shown): HintId? {
        val others = FakeHints.SHARED.map { it.id.key }.toSet() - HintId.HOLD_TO_LOCK.key
        return HintRules.next(signals, targets, others, FakeHints.SHARED)?.id
    }

    @Test
    fun dueWhileAModifierWaitsAgain() {
        assertEquals(HintId.HOLD_TO_LOCK, next(game.copy(modifierWaiting = true)))
    }

    @Test
    fun notBeforeItsTappedForKeyAfterKey() {
        assertNull(next(game))
    }

    @Test
    fun onlyWithTheWaitingKeyOnScreen() {
        assertNull(next(game.copy(modifierWaiting = true), targets = emptySet()))
    }
}
