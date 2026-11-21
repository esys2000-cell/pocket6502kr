package com.rainbowdev.pocket.atari.online

import com.rainbowdev.pocket.online.OnlineEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Atarimania library listed from its index ([AtarimaniaSource]). */
class AtarimaniaSourceTest {
    private val index = AtarimaniaIndex.parse("""
        {"version": 1, "games": [
          {"game": "boulder-dash-atari-1", "title": "Boulder Dash", "year": "1984", "publisher": "First Star Software",
           "downloads": ["Boulder_Dash.zip"]},
          {"game": "bruce-lee-atari-2", "title": "Bruce Lee", "year": "1984", "downloads": ["Bruce_Lee.zip"]},
          {"game": "elite-atari-3", "title": "Elite", "downloads": ["Elite_V1.00.zip", "Elite_V1.01.zip"]},
          {"game": "3-d-pac-atari-4", "title": "3-D Pac", "year": "1988", "publisher": "AMC-Soft", "downloads": ["3_D_Pac_AMC_Soft.zip"]}
        ]}
    """)
    private val source = AtarimaniaSource { index }

    private fun list(place: AtarimaniaPlace) = runBlocking { source.list(place) }

    @Test
    fun theTopListsTheLettersThatHaveGamesThenTheOthers() {
        assertEquals(listOf("B", "E", AtarimaniaSource.OTHERS), list(AtarimaniaPlace.Top).map { it.name })
    }

    @Test
    fun aLettersGameWithOneDownloadIsItsZipShownByTitleYearAndPublisher() {
        assertEquals(
            listOf(
                OnlineEntry.File("Boulder_Dash.zip", AtarimaniaSource.DUMPS + "Boulder_Dash.zip", "Boulder Dash · 1984 · First Star Software"),
                OnlineEntry.File("Bruce_Lee.zip", AtarimaniaSource.DUMPS + "Bruce_Lee.zip", "Bruce Lee · 1984")
            ),
            list(AtarimaniaPlace.Shelf("B"))
        )
    }

    @Test
    fun aGameWithSeveralDownloadsIsAPlaceListingEachVersion() {
        val elite = list(AtarimaniaPlace.Shelf("E")).single() as OnlineEntry.Place
        assertEquals("Elite (2)", elite.name)
        assertEquals(listOf("Elite V1.00", "Elite V1.01"), list(elite.place).map { (it as OnlineEntry.File).shown })
    }

    @Test
    fun aDumpsNameIsEscapedInItsAddress() {
        val dump = "Tass_Times in Tonetown.zip"
        val game = AtarimaniaIndex.Game("Tass Times", downloads = listOf(dump))
        val file = runBlocking { AtarimaniaSource { AtarimaniaIndex(listOf(game)) }.list(AtarimaniaPlace.Shelf("T")) }.single()
        assertEquals(AtarimaniaSource.DUMPS + "Tass_Times%20in%20Tonetown.zip", (file as OnlineEntry.File).url)
    }

    @Test
    fun theAtarisFilesAreUnpackedAndOthersArent() {
        listOf("a.atr", "b.XEX", "c.cas", "d.car", "e.rom", "f.dcm", "g.atx", "h.xfd", "i.com").forEach {
            assertTrue("$it is the Atari's", source.media.isMedia(it))
        }
        assertFalse("a game's notes", source.media.isMedia("Bursting Cherry Slots.txt"))
        assertTrue("a dump is listed", source.media.isListed("Boulder_Dash.zip"))
    }

    @Test
    fun theShippedIndexReadsAndEveryGameHasADownload() {
        val games = AtarimaniaIndex.bundled().games
        assertTrue(games.isNotEmpty())
        assertTrue(games.all { game -> game.title.isNotBlank() && game.downloads.isNotEmpty() && game.downloads.all { it.endsWith(".zip", ignoreCase = true) } })
    }

    @Test
    fun aTitleStartingWithAnythingButALetterIsUnderTheOthers() {
        assertEquals("B", AtarimaniaSource.shelf("Boulder Dash"))
        assertEquals("B", AtarimaniaSource.shelf("'Bruce' Lee"))
        assertEquals(AtarimaniaSource.OTHERS, AtarimaniaSource.shelf("3-D Pac"))
    }
}
