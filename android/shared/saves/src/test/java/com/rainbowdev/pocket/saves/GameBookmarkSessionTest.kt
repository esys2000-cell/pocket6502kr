package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.OrbSlots.D1
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameBookmarkSessionTest {
    private fun bookmark(id: String, hidden: Boolean = false) =
        GameBookmark(id = id, media = mapOf(D1.id to SavedMedium("$id.dsk", uri = null, hash = null, path = null)), hidden = hidden)

    @Test
    fun theNewSessionReplacesTheOldOneAndKeepsSaveStates() {
        val saves = listOf(bookmark("a"), bookmark("b"))
        val old = bookmark("session-old", hidden = true)
        val new = bookmark("session-new", hidden = true)

        val (list, replaced) = GameBookmarkManager.withSession(saves + old, new)

        assertEquals(listOf("session-new", "a", "b"), list.map { it.id })
        assertEquals(listOf("session-old"), replaced.map { it.id })
    }

    @Test
    fun theFirstSessionReplacesNothing() {
        val (list, replaced) = GameBookmarkManager.withSession(
            listOf(bookmark("a")), bookmark("session-1", hidden = true)
        )
        assertEquals(listOf("session-1", "a"), list.map { it.id })
        assertTrue(replaced.isEmpty())
    }

    @Test
    fun strayExtraSessionsAreAllReplaced() {
        val (list, replaced) = GameBookmarkManager.withSession(
            listOf(bookmark("session-1", true), bookmark("a"), bookmark("session-2", true)),
            bookmark("session-3", hidden = true)
        )
        assertEquals(1, list.count { it.hidden })
        assertEquals(setOf("session-1", "session-2"), replaced.map { it.id }.toSet())
    }

    @Test
    fun savingTheSameSessionAgainDoesntDeleteItsFiles() {
        val session = bookmark("session-1", hidden = true)
        val (list, replaced) = GameBookmarkManager.withSession(listOf(session), session)
        assertEquals(listOf("session-1"), list.map { it.id })
        assertTrue(replaced.isEmpty())
    }

    @Test
    fun theLoadListHidesTheSessionAndPutsLastPlayedFirst() {
        val shown = GameBookmarkManager.shownSaves(listOf(
            bookmark("old").copy(lastPlayed = 1),
            bookmark("session-1", hidden = true).copy(lastPlayed = 9),
            bookmark("new").copy(lastPlayed = 5)
        ))
        assertEquals(listOf("new", "old"), shown.map { it.id })
    }
}
