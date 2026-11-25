package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one hint on a game page's MODEL/ROM box: what BOOT starts the game on, and what SYS and AUTO mean. */
class StartsOnHintTest {
    private val page = HintSignals(front = HintLayer.LIBRARY)

    /** The hint due with [targets] on screen, every hint but [unseen] already seen. */
    private fun next(targets: Set<HintTarget>, signals: HintSignals, unseen: Set<HintId>): HintId? {
        val others = FakeHints.SHARED.map { it.id.key }.toSet() - unseen.map { it.key }.toSet()
        return HintRules.next(signals, targets, others, FakeHints.SHARED)?.id
    }

    @Test
    fun theBoxSaysWhatBootStartsTheGameOnWhereverItShows() {
        assertEquals("every game's box has it, a MODEL alone as much as a ROM",
            HintId.PAGE_STARTS_ON, next(setOf(HintTarget.PAGE_STARTS_ON), page, setOf(HintId.PAGE_STARTS_ON)))
        assertNull("not over a popup on the page",
            next(setOf(HintTarget.PAGE_STARTS_ON), HintSignals(front = HintLayer.DIALOG), setOf(HintId.PAGE_STARTS_ON)))
    }

    @Test
    fun theLineHasOneHintThatExplainsAuto() {
        val onLine = FakeHints.SHARED.filter { HintTarget.PAGE_STARTS_ON in it.targets }
        assertEquals("two bubbles in a row on one line confused players", listOf(HintId.PAGE_STARTS_ON), onLine.map { it.id })
        val text = onLine.single().text
        assertTrue("it says what AUTO picks, the game's model before SYS → MODEL's: $text", "AUTO picks the model this game needs" in text)
        assertTrue("SYS is no choice on the page any more: $text", "SYS is" !in text)
    }
}
