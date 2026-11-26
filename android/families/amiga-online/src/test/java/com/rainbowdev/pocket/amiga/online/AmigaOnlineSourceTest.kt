package com.rainbowdev.pocket.amiga.online

import com.rainbowdev.pocket.online.LetterShelves
import com.rainbowdev.pocket.online.OnlineEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Amiga library, WHDownload's and A500 Archive's games as one, listed from its index ([AmigaOnlineSource]). */
class AmigaOnlineSourceTest {
    private val index = AmigaOnlineIndex.parse("""
        {"games": [
          {"title": "A-Train", "floppy": ["A-Train (Maxis + Artdink + Ocean).zip"],
           "whdload": ["games/A/ATrain_v1.2_1010.lha", "games/A/ATrain_v1.2_De.lha"]},
          {"title": "Agony", "whdload": ["games/A/Agony_v1.3.lha"]},
          {"title": "Hyperion", "floppy": ["Hyperion (Offence + Kompart).zip"]},
          {"title": "1000cc Turbo", "whdload": ["games/0/1000ccTurbo_v1.0.lha"]}
        ]}
    """)
    private val source = AmigaOnlineSource { index }

    private fun list(place: AmigaOnlinePlace) = runBlocking { source.list(place) }

    @Test
    fun theTopListsTheLettersThatHaveGamesThenTheOthers() {
        assertEquals(listOf("A", "H", LetterShelves.OTHERS), list(AmigaOnlinePlace.Top).map { it.name })
    }

    @Test
    fun aLetterListsEveryDownloadByItsFilesOwnNameAGamesFilesTogether() {
        assertEquals(
            listOf(
                OnlineEntry.File("A-Train (Maxis + Artdink + Ocean).zip", AmigaOnlineSource.A500A_GAMES + "A-Train%20%28Maxis%20%2B%20Artdink%20%2B%20Ocean%29.zip"),
                OnlineEntry.File("ATrain_v1.2_1010.lha", AmigaOnlineSource.WHDOWNLOAD + "games/A/ATrain_v1.2_1010.lha"),
                OnlineEntry.File("ATrain_v1.2_De.lha", AmigaOnlineSource.WHDOWNLOAD + "games/A/ATrain_v1.2_De.lha"),
                OnlineEntry.File("Agony_v1.3.lha", AmigaOnlineSource.WHDOWNLOAD + "games/A/Agony_v1.3.lha")
            ),
            list(AmigaOnlinePlace.Shelf("A"))
        )
        assertEquals("shown by the name it's saved under", "ATrain_v1.2_De", (list(AmigaOnlinePlace.Shelf("A"))[2] as OnlineEntry.File).shown)
    }

    @Test
    fun theAmigasDisksAndWhdloadGamesAreMediaAndZipsAreListed() {
        listOf("a.adf", "b.ADZ", "c.dms", "d.lha").forEach { assertTrue("$it is the Amiga's", source.media.isMedia(it)) }
        assertTrue("an A500 Archive download", source.media.isListed("A-Train (Maxis + Artdink + Ocean).zip"))
    }

    @Test
    fun theShippedIndexReadsAndEveryGameHasADownload() {
        val games = AmigaOnlineIndex.bundled().games
        assertTrue("the shipped index has games", games.size > 1000)
        assertTrue("each has a title and a download", games.all { it.title.isNotBlank() && it.downloads > 0 })
        assertTrue("WHDLoad games are .lha", games.all { game -> game.whdload.all { it.endsWith(".lha") } })
    }
}
