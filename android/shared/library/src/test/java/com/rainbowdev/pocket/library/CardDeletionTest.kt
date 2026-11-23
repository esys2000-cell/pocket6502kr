package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What DELETE in the grid takes, and asks (CardDeletion), on the Orb. */
class CardDeletionTest {
    private val catalog = DiskCatalog(
        games = mapOf("hop" to DiskCatalog.Game("hop", "Hop")),
        disks = listOf("hop side a.dsk", "hop side b.dsk", "hop side c.dsk")
            .associateWith { DiskCatalog.Disk(it, "hop") }
    )

    /** Hop's sides A and B are here (C isn't: it's another folder's); Lode is a card of its own. */
    private val games = GameGrouper.build(
        listOf("Hop Side A.dsk", "Hop Side B.dsk", "Lode.dsk"), catalog, ORB_GAMES_APART,
        TEST_ROM_CHOICES, OrbModel.CATALOG, OrbSlots.ALL
    )
    private val hop = games.single { it.id == "hop" }
    private val lode = games.single { it.id != "hop" }
    private val saves = GameLibrary.SubFolder("SAVES", "doc:saves")
    private val extras = GameLibrary.SubFolder("EXTRAS", "doc:extras")
    private val folders = listOf(saves, extras)

    private fun deletion(selection: CardSelection) = CardDeletion.of(selection, games, folders)

    @Test
    fun aCardsFilesInThisFolderGoNotADiskItOnlyNamesFromElsewhere() {
        val d = deletion(CardSelection(games = setOf("hop")))
        assertEquals(listOf("Hop Side A.dsk", "Hop Side B.dsk"), d.files.sorted())
        assertEquals("Delete ${hop.fullTitle}?", d.title)
        assertEquals("That's 2 files in this folder. This can't be undone.", d.message)
    }

    @Test
    fun oneFileIsSaidAsOne() {
        assertEquals("That's 1 file in this folder. This can't be undone.", deletion(CardSelection(games = setOf(lode.id))).message)
    }

    @Test
    fun aFolderGoesWithEverythingInIt() {
        val d = deletion(CardSelection(folders = setOf("doc:saves")))
        assertEquals(listOf(saves), d.folders)
        assertEquals("Delete the folder SAVES?", d.title)
        assertEquals("The folder goes with everything in it. This can't be undone.", d.message)
    }

    @Test
    fun cardsAndFoldersTogetherAreCounted() {
        val d = deletion(CardSelection(games = setOf("hop", lode.id), folders = setOf("doc:saves", "doc:extras")))
        assertEquals(4, d.count)
        assertEquals("Delete 2 games and 2 folders?", d.title)
        assertEquals("That's 3 files in this folder. Folders go with everything in them. This can't be undone.", d.message)
    }

    @Test
    fun aSelectedCardNoLongerShownCountsForNothing() {
        val d = deletion(CardSelection(games = setOf("gone")))
        assertTrue(d.isEmpty)
        assertEquals(0, d.count)
    }

    @Test
    fun aSecondHoldTakesATileOutOfTheSelection() {
        val once = CardSelection().toggleGame("hop").toggleFolder("doc:saves")
        assertEquals(CardSelection(games = setOf("hop"), folders = setOf("doc:saves")), once)
        assertTrue(once.toggleGame("hop").toggleFolder("doc:saves").isEmpty)
    }
}
