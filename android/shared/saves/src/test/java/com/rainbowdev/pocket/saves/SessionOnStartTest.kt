package com.rainbowdev.pocket.saves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SAVES → AUTOSAVE SESSION: stored ids never change; what each choice saves and offers. */
class SessionOnStartTest {

    @Test
    fun storedIdsNeverChange() {
        // Phones have these in their settings: renaming one would reset everyone's choice.
        assertEquals(
            mapOf("continue" to SessionOnStart.CONTINUE, "resume" to SessionOnStart.RESUME_AT_ONCE,
                "quiet" to SessionOnStart.DONT_OFFER, "off" to SessionOnStart.OFF),
            SessionOnStart.entries.associateBy { it.id }
        )
    }

    @Test
    fun unknownOrMissingIdsReadAsTheDefault() {
        assertEquals(SessionOnStart.CONTINUE, SessionOnStart.DEFAULT)
        assertEquals(SessionOnStart.DEFAULT, SessionOnStart.fromId(null))
        assertEquals(SessionOnStart.DEFAULT, SessionOnStart.fromId("from-a-newer-version"))
        assertEquals(SessionOnStart.OFF, SessionOnStart.fromId("off"))
    }

    @Test
    fun onlyOffSkipsSavingAndOnlyTwoOffer() {
        assertEquals(listOf(SessionOnStart.OFF), SessionOnStart.entries.filter { !it.saves })
        assertTrue(SessionOnStart.CONTINUE.offers)
        assertTrue(SessionOnStart.RESUME_AT_ONCE.offers)
        assertFalse("saved, but nothing on start", SessionOnStart.DONT_OFFER.offers)
        assertFalse(SessionOnStart.OFF.offers)
    }
}
