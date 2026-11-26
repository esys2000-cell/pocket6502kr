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
          {"title": "A-Train",
           "floppy": [{"zip": "A-Train (Maxis + Artdink + Ocean).zip", "credits": "Maxis + Artdink + Ocean"}],
           "whdload": [{"file": "games/A/ATrain_v1.2_1010.lha", "size": 615004},
                       {"file": "games/A/ATrain_v1.2_De.lha", "version": "De"}]},
          {"title": "Agony", "whdload": [{"file": "games/A/Agony_v1.3.lha"}]},
          {"title": "Hyperion", "floppy": [{"zip": "Hyperion (Offence + Kompart).zip", "credits": "Offence + Kompart"}]},
          {"title": "1000cc Turbo", "whdload": [{"file": "games/0/1000ccTurbo_v1.0.lha"}]}
        ]}
    """)
    private val source = AmigaOnlineSource { index }

    private fun list(place: AmigaOnlinePlace) = runBlocking { source.list(place) }

    @Test
    fun theTopListsTheLettersThatHaveGamesThenTheOthers() {
        assertEquals(listOf("A", "H", LetterShelves.OTHERS), list(AmigaOnlinePlace.Top).map { it.name })
    }

    @Test
    fun aGameWithOneDownloadIsItsFileShownByTitleAndCredits() {
        val shelf = list(AmigaOnlinePlace.Shelf("A"))
        assertEquals(
            OnlineEntry.File("Agony_v1.3.lha", AmigaOnlineSource.WHDOWNLOAD + "games/A/Agony_v1.3.lha", "Agony"),
            shelf.last()
        )
        assertEquals(
            OnlineEntry.File("Hyperion (Offence + Kompart).zip", AmigaOnlineSource.A500A_GAMES + "Hyperion%20%28Offence%20%2B%20Kompart%29.zip",
                "Hyperion · Offence + Kompart"),
            list(AmigaOnlinePlace.Shelf("H")).single()
        )
    }

    @Test
    fun aGameOnBothSitesHasARowForEachWayItComesThenItsOtherVersions() {
        val train = list(AmigaOnlinePlace.Shelf("A")).take(3)
        assertEquals(
            listOf("A-Train · Maxis + Artdink + Ocean", "A-Train"),
            train.take(2).map { (it as OnlineEntry.File).shown }
        )
        val others = train[2] as OnlineEntry.Place
        assertEquals("A-Train · other versions (1)", others.name)
        val german = list(others.place).single() as OnlineEntry.File
        assertEquals("shown by the name it's saved under", "ATrain_v1.2_De", german.shown)
        assertEquals("ATrain_v1.2_De.lha", german.name)
    }

    @Test
    fun anOtherVersionIsShownByItsFilesOwnName() {
        val elite = AmigaOnlineIndex.Game("Elite", whdload = listOf(
            AmigaOnlineIndex.Whdload("games/E/Elite_v1.3.lha"), AmigaOnlineIndex.Whdload("games/E/Elite_v1.4.lha")))
        val source = AmigaOnlineSource { AmigaOnlineIndex(listOf(elite)) }
        val others = runBlocking { source.list(AmigaOnlinePlace.OtherVersions(elite)) }
        assertEquals(listOf("Elite_v1.4"), others.map { (it as OnlineEntry.File).shown })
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
        assertTrue("WHDLoad games are .lha", games.all { game -> game.whdload.all { it.file.endsWith(".lha") } })
    }
}
