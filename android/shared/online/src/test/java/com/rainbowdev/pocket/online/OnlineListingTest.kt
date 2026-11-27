package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.core.OrbModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class OnlineListingTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    /** Each place's listing; a place in [held] answers once it's completed. */
    private val places = mutableMapOf<String, List<OnlineEntry<String>>>()
    private val held = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val source = object : OnlineSource<String> {
        override val family = OrbModel.FAMILY
        override val sites = listOf("the Orb site")
        override val title = "Orb site"
        override val top = "/"
        override val media = ORB_MEDIA
        override suspend fun list(place: String): List<OnlineEntry<String>> {
            held[place]?.await()
            return places[place] ?: throw IOException("Not found")
        }
    }
    private val listing = OnlineListing(source, scope, io = Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun aPlaceIsListed() {
        places["/"] = listOf(OnlineEntry.Place("Games", "/games"), OnlineEntry.File("Karateka.dsk", "u"))
        listing.open("/")
        assertEquals(places["/"], listing.entries)
        assertFalse(listing.loading)
        assertNull(listing.errorMsg)
    }

    @Test
    fun aFailedListingSaysWhy() {
        listing.open("/nowhere")
        assertEquals("Not found", listing.errorMsg)
        assertFalse(listing.loading)
    }

    @Test
    fun aListingStillComingForThePlaceLeftIsDropped() {
        places["/slow"] = listOf(OnlineEntry.File("Old.dsk", "u1"))
        places["/games"] = listOf(OnlineEntry.File("New.dsk", "u2"))
        held["/slow"] = CompletableDeferred()
        listing.open("/slow")
        assertTrue(listing.loading)
        listing.open("/games")
        held.getValue("/slow").complete(Unit)
        assertEquals(places["/games"], listing.entries)
    }

    @Test
    fun itSaysWhichPlaceIsListedOnlyOnceItsRead() {
        places["/games"] = listOf(OnlineEntry.File("New.dsk", "u2"))
        held["/games"] = CompletableDeferred()
        listing.open("/games")
        assertNull("still reading: the entries shown aren't /games' yet", listing.listed)
        held.getValue("/games").complete(Unit)
        assertEquals("/games", listing.listed)
        listing.open("/nowhere")
        assertEquals("a failed place is listed too, with its error", "/nowhere", listing.listed)
    }

    @Test
    fun eachOpenIsCountedSoAListingReadBeforeItIsntTakenForANewOne() {
        places["/"] = listOf(OnlineEntry.File("Old.dsk", "u1"))
        listing.open("/")
        val asked = listing.opens
        assertEquals("/", listing.listed)
        listing.open("/")
        assertTrue("opened again after it was asked", listing.opens > asked)
    }
}
