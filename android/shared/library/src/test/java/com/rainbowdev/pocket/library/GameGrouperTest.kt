package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.media.DiskNaming
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.FakeDiskFolder
import org.junit.Assert.assertEquals
import org.junit.Test

/** Cards from a folder's files on the Orb: what a download's files do (LibraryEdits.downloads). */
class GameGrouperTest {
    /** The Orb's rules, with a matcher that keeps every name apart, as names like "Gold _ 16K" and "Gold _ 32K" are. */
    private val rules = object : GameRules by ORB_GAMES {
        override val naming = object : DiskNaming by ORB_GAMES.naming {
            override fun groups(names: List<String>) = names.indices.map { listOf(it) }
        }
        override fun forDisks(disks: DiskNames): GameRules = this
    }

    private val catalog = DiskCatalog(
        games = listOf("hop", "jump").associateWith { DiskCatalog.Game(it, it.uppercase()) },
        disks = mapOf(
            "hop side a.dsk" to DiskCatalog.Disk("hop side a.dsk", "hop", boot = true),
            "jump.dsk" to DiskCatalog.Disk("jump.dsk", "jump")
        )
    )

    private fun saved(files: List<String>) = DownloadSaved(DiskPlace.root(FakeDiskFolder()), files)

    private fun cards(files: List<String>, edits: LibraryEdits = LibraryEdits()): Map<String, List<String>> =
        GameGrouper.build(files, catalog, rules, TEST_ROM_CHOICES, OrbModel.CATALOG, OrbSlots.ALL, edits)
            .associate { game -> game.id to game.presentDisks.map { it.fileName }.sorted() }

    @Test
    fun aDownloadsFilesTheCatalogDoesntKnowShareOneCard() {
        val files = listOf("Gold 16K.dsk", "Gold 32K.dsk")
        assertEquals("without the download's record, the names split them", 2, cards(files).size)

        val downloaded = LibraryEdits().withDownload(saved(files), "local:/gold")
        assertEquals(mapOf("local:/gold" to files), cards(files, downloaded))
    }

    @Test
    fun aDownloadsFilesTheCatalogDoesntKnowJoinItsOneCatalogGame() {
        val files = listOf("Hop Side A.dsk", "Hop.do")
        val downloaded = LibraryEdits().withDownload(saved(files), "local:/hop")
        assertEquals("the card keeps the catalog's game, its title and BOOT", mapOf("hop" to files.sorted()), cards(files, downloaded))
    }

    @Test
    fun aDownloadTheCatalogKnowsWhollyKeepsItsCatalogCards() {
        val files = listOf("Hop Side A.dsk", "Jump.dsk")
        val downloaded = LibraryEdits().withDownload(saved(files), "local:/pack")
        assertEquals(mapOf("hop" to listOf("Hop Side A.dsk"), "jump" to listOf("Jump.dsk")), cards(files, downloaded))
    }

    @Test
    fun withSeveralCatalogGamesInADownloadItsOtherFilesGoByTheirNames() {
        val files = listOf("Hop Side A.dsk", "Jump.dsk", "Extra.dsk")
        val downloaded = LibraryEdits().withDownload(saved(files), "local:/pack")
        assertEquals("no one game to join, so the matcher's card",
            listOf("Extra.dsk"), cards(files, downloaded).getValue(GameGrouper.localId("Extra.dsk")))
    }

    @Test
    fun moveToTitleBeatsTheDownload() {
        val files = listOf("Gold 16K.dsk", "Gold 32K.dsk")
        val edits = LibraryEdits(moves = mapOf("gold 32k.dsk" to "local:/elsewhere")).withDownload(saved(files), "local:/gold")
        assertEquals(mapOf("local:/gold" to listOf("Gold 16K.dsk"), "local:/elsewhere" to listOf("Gold 32K.dsk")), cards(files, edits))
    }

    @Test
    fun aDownloadOfOneFileKeepsNoRecord() {
        assertEquals(LibraryEdits(), LibraryEdits().withDownload(saved(listOf("Lode.dsk")), "local:/lode"))
    }

    @Test
    fun aFileFromALaterDownloadGoesWithThatOne() {
        val first = LibraryEdits().withDownload(saved(listOf("Disk 1.dsk", "Crown.dsk")), "local:/crown")
        val later = first.withDownload(saved(listOf("Disk 1.dsk", "Dagger.dsk")), "local:/dagger")
        assertEquals(
            mapOf("local:/crown" to listOf("Crown.dsk"), "local:/dagger" to listOf("Dagger.dsk", "Disk 1.dsk")),
            cards(listOf("Disk 1.dsk", "Crown.dsk", "Dagger.dsk"), later)
        )
    }
}
