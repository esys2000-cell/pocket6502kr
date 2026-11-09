package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.OrbSlots.D1
import com.rainbowdev.pocket.saves.SaveStatePicks.DAY_MS
import com.rainbowdev.pocket.saves.SaveStatePicks.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The save-state list's PICK rules. */
class SaveStatePicksTest {
    private val now = 1_000 * DAY_MS

    private fun save(id: String, game: String, savedDaysAgo: Int?, playedDaysAgo: Int = 0, hidden: Boolean = false) =
        GameBookmark(
            id = id, media = mapOf(D1.id to SavedMedium("$game.dsk", uri = null, hash = null, path = null)), gameTitle = game, hidden = hidden,
            createdAt = savedDaysAgo?.let { now - it * DAY_MS },
            lastPlayed = now - playedDaysAgo * DAY_MS
        )

    private val session = save("session-1", "Karateka", savedDaysAgo = 400, hidden = true)
    private val saves = listOf(
        session,
        save("k1", "Karateka", savedDaysAgo = 1),
        save("k2", "Karateka", savedDaysAgo = 40),
        save("k3", "Karateka", savedDaysAgo = 200),
        save("l1", "Lode Runner", savedDaysAgo = 100),
        save("old", "Choplifter", savedDaysAgo = null, playedDaysAgo = 50)
    )

    @Test
    fun olderThanPicksByTheSaveDate() {
        assertEquals(setOf("k2", "k3", "l1", "old"), SaveStatePicks.pick(Rule.OlderThan(30), saves, now))
        assertEquals(setOf("k3"), SaveStatePicks.pick(Rule.OlderThan(150), saves, now))
    }

    @Test
    fun aSaveWithNoSaveDateCountsByLastPlayed() {
        assertTrue("old" in SaveStatePicks.pick(Rule.OlderThan(45), saves, now))
        assertTrue("old" !in SaveStatePicks.pick(Rule.OlderThan(60), saves, now))
    }

    @Test
    fun keepNewestKeepsThatManyOfEachGame() {
        assertEquals(setOf("k2", "k3"), SaveStatePicks.pick(Rule.KeepNewest(1), saves, now))
        assertEquals(setOf("k3"), SaveStatePicks.pick(Rule.KeepNewest(2), saves, now))
    }

    @Test
    fun noRulePicksTheAutosaveSession() {
        val rules = listOf(Rule.OlderThan(1), Rule.KeepNewest(0))
        for (rule in rules) assertTrue(rule.toString(), "session-1" !in SaveStatePicks.pick(rule, saves, now))
    }
}
