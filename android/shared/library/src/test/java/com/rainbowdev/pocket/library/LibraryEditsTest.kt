package com.rainbowdev.pocket.library

import org.junit.Assert.assertEquals
import org.junit.Test

/** What a folder's cards keep when DELETE takes files away (LibraryEdits.withoutFiles). */
class LibraryEditsTest {
    @Test
    fun aDeletedFilesMoveAndAsWhichDiskGoButTheCardItJoinedStays() {
        val edits = LibraryEdits(
            moves = mapOf("side b.dsk" to "hop", "extra.dsk" to "hop"),
            asDisk = mapOf("side b.dsk" to "hop b.dsk"),
            choices = mapOf("hop" to CardChoices(name = "Hop!"))
        )
        val after = edits.withoutFiles(listOf("Side B.dsk"))
        assertEquals(
            LibraryEdits(moves = mapOf("extra.dsk" to "hop"), choices = mapOf("hop" to CardChoices(name = "Hop!"))),
            after.edits
        )
        assertEquals("a catalog game is no home-made card", emptySet<String>(), after.goneCards)
    }

    @Test
    fun aHomeMadeCardLeftWithNoFileGoesWithItsNameAndSettings() {
        val edits = LibraryEdits(
            cards = mapOf("gold.dsk" to "local:/gold"),
            choices = mapOf("local:/gold" to CardChoices(
                name = "Gold", boot = "gold.dsk", rom = "01", model = 4, machine = "orb_grand", programs = listOf("A", "B")
            ))
        )
        val after = edits.withoutFiles(listOf("Gold.dsk"))
        assertEquals(LibraryEdits(), after.edits)
        assertEquals(setOf("local:/gold"), after.goneCards)
    }

    @Test
    fun aHomeMadeCardWithAFileLeftStays() {
        val edits = LibraryEdits(
            cards = mapOf("gold 16k.dsk" to "local:/gold", "gold 32k.dsk" to "local:/gold"),
            choices = mapOf("local:/gold" to CardChoices(name = "Gold"))
        )
        val after = edits.withoutFiles(listOf("Gold 16K.dsk"))
        assertEquals(LibraryEdits(cards = mapOf("gold 32k.dsk" to "local:/gold"), choices = mapOf("local:/gold" to CardChoices(name = "Gold"))), after.edits)
        assertEquals(emptySet<String>(), after.goneCards)
    }

    @Test
    fun aDownloadsCardStaysWhileOneOfItsFilesIsThere() {
        val edits = LibraryEdits(downloads = mapOf("a.dsk" to "local:/d", "b.dsk" to "local:/d"), choices = mapOf("local:/d" to CardChoices(name = "D")))
        assertEquals(setOf("local:/d"), edits.withoutFiles(listOf("a.dsk", "b.dsk")).goneCards)
        assertEquals(LibraryEdits(downloads = mapOf("b.dsk" to "local:/d"), choices = mapOf("local:/d" to CardChoices(name = "D"))), edits.withoutFiles(listOf("a.dsk")).edits)
    }

    /** A card given a saved id takes all its choices with it: none can be left behind. */
    @Test
    fun pinningAHomeMadeCardMovesEveryChoice() {
        val all = CardChoices(name = "Gold", programs = listOf("A"), boot = "gold.dsk", rom = "01", model = 4, machine = "orb_grand",
            starts = mapOf("A" to StartFile("gold.dsk", "A", FileType("B"))))
        val card = GameGrouper.build(listOf("Gold.dsk"), DiskCatalog(emptyMap(), emptyMap()), ORB_GAMES, TEST_ROM_CHOICES,
            com.rainbowdev.pocket.core.OrbModel.CATALOG, com.rainbowdev.pocket.core.OrbSlots.ALL).single()
        val (pinned, id) = LibraryEdits(choices = mapOf(card.id to all)).pin(card) { "local:/gold" }
        assertEquals(mapOf(id to all), pinned.choices)
    }

    @Test
    fun bootAndStartAProgramForgetADeletedDisk() {
        val start = StartFile("hop b.dsk", "HOP", FileType("B"))
        val edits = LibraryEdits(
            choices = mapOf("hop" to CardChoices(boot = "hop b.dsk", starts = mapOf("Hop" to start, "Jump" to start.copy(disk = "hop a.dsk"))))
        )
        assertEquals(
            LibraryEdits(choices = mapOf("hop" to CardChoices(starts = mapOf("Jump" to start.copy(disk = "hop a.dsk"))))),
            edits.withoutFiles(listOf("Hop B.dsk")).edits
        )
    }
}
