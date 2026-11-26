package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.OrbSlots.D1
import com.rainbowdev.pocket.saves.SaveStatePicks.DAY_MS
import com.rainbowdev.pocket.saves.SaveStatePicks.Rule
import com.rainbowdev.pocket.saves.SaveStateSelection.Several
import com.rainbowdev.pocket.saves.SaveStateSelection.Single
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** SAVES → SAVE STATES' choice: one save picked, or several ticked while selecting. */
class SaveStateSelectionTest {
    private val now = 1_000 * DAY_MS

    private fun save(id: String, savedDaysAgo: Int = 1, hidden: Boolean = false) = GameBookmark(
        id = id, media = mapOf(D1.id to SavedMedium("game.dsk", uri = null, hash = null, path = null)), gameTitle = "Game",
        hidden = hidden, createdAt = now - savedDaysAgo * DAY_MS, lastPlayed = now
    )

    private val session = save("session-1", savedDaysAgo = 400, hidden = true)
    private val first = save("a")
    private val second = save("b", savedDaysAgo = 90)
    private val shown = listOf(session, first, second)

    @Test
    fun aTapPicksOneSaveAndASecondTapUnpicksIt() {
        val picked = SaveStateSelection.NONE.tap(first)
        assertEquals(first, picked.picked(shown))
        assertEquals("another tap picks that one instead", second, picked.tap(second).picked(shown))
        assertNull("tapped again, it's unpicked", picked.tap(first).picked(shown))
    }

    @Test
    fun aLongPressStartsSelectingWithThatSaveTicked() {
        val held = Single(picked = second.id).hold(first)
        assertTrue("selecting, as SELECT starts it", held.selecting)
        assertEquals("only the save held is ticked: the one picked before isn't", listOf(first), held.ticked(shown))
    }

    @Test
    fun whileSelectingATapOrALongPressTicksAndUnticks() {
        val selecting = SaveStateSelection.SELECTING.tap(first).hold(second)
        assertEquals(listOf(first, second), selecting.ticked(shown))
        assertEquals("tapped again, it's unticked", listOf(second), selecting.tap(first).ticked(shown))
        assertEquals("held again, too", listOf(first), selecting.hold(second).ticked(shown))
        assertNull("while selecting, nothing is picked for RESUME", selecting.picked(shown))
    }

    @Test
    fun onlyTheSavesShownCount() {
        val ticked = Several(setOf(first.id, second.id))
        assertEquals("FIND hid the second: DELETE (n) leaves it", listOf(first), ticked.ticked(listOf(first)))
        assertNull("a picked save filtered away isn't picked", Single(second.id).picked(listOf(first)))
        assertFalse("nor shows lit", Single("gone").isChosen(first))
    }

    @Test
    fun allTicksEverySaveButTheAutosaveSessionAndThenNone() {
        val all = SaveStateSelection.SELECTING.allOrNone(shown)
        assertEquals("ALL skips AUTOSAVE SESSION, as PICK…'s rules do", listOf(first, second), all.ticked(shown))
        assertTrue("ALL is now NONE", all.allTicked(shown))
        assertEquals("NONE", emptyList<GameBookmark>(), all.allOrNone(shown).ticked(shown))
        assertTrue("the session ticked by hand stays ticked with ALL", all.tap(session).allTicked(shown))
        assertFalse("with no saves but the session, there's nothing for ALL", SaveStateSelection.SELECTING.allTicked(listOf(session)))
    }

    @Test
    fun pickTicksWhatItsRuleTicksAndNothingElse() {
        val picked = SaveStateSelection.picked(Rule.OlderThan(30), shown, now)
        assertEquals("the save of 90 days ago; not the session, though older", listOf(second), picked.ticked(shown))
    }

    @Test
    fun doneEndsSelectingWithNothingChosen() {
        val done = SaveStateSelection.NONE
        assertFalse(done.selecting)
        assertTrue("nothing picked, nothing ticked", shown.none(done::isChosen))
    }
}
