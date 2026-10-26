package com.pocket6502.disk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameBookmarkSessionTest {
    private fun bookmark(id: String, hidden: Boolean = false) =
        GameBookmark(id = id, diskUri = "", diskName = "$id.dsk", hidden = hidden)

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

    @Test
    fun aKeptSessionBecomesANormalSaveWithItsOwnFiles() {
        val session = bookmark("session-1", hidden = true).copy(
            saveStatePath = "/s/session-1.yaml", gameTitle = "Ultima V", createdAt = 42
        )
        val kept = GameBookmarkManager.keptAsSave(session, "abc", "/s/abc.yaml")

        assertEquals("abc", kept.id)
        assertEquals(false, kept.hidden)
        assertEquals("/s/abc.jpg", kept.thumbnailPath)
        // Everything else is the session's: same game, same time saved.
        assertEquals(session.copy(id = "abc", hidden = false, saveStatePath = "/s/abc.yaml"), kept)
        assertEquals(listOf("abc"), GameBookmarkManager.shownSaves(listOf(kept)).map { it.id })
    }
}
