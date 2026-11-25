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
            renames = mapOf("hop" to "Hop!")
        )
        val after = edits.withoutFiles(listOf("Side B.dsk"))
        assertEquals(
            LibraryEdits(moves = mapOf("extra.dsk" to "hop"), renames = mapOf("hop" to "Hop!")),
            after.edits
        )
        assertEquals("a catalog game is no home-made card", emptySet<String>(), after.goneCards)
    }

    @Test
    fun aHomeMadeCardLeftWithNoFileGoesWithItsNameAndSettings() {
        val edits = LibraryEdits(
            cards = mapOf("gold.dsk" to "local:/gold"),
            renames = mapOf("local:/gold" to "Gold"),
            boots = mapOf("local:/gold" to "gold.dsk"),
            roms = mapOf("local:/gold" to "01"),
            models = mapOf("local:/gold" to 4),
            machines = mapOf("local:/gold" to "orb_grand"),
            programs = mapOf("local:/gold" to listOf("A", "B"))
        )
        val after = edits.withoutFiles(listOf("Gold.dsk"))
        assertEquals(LibraryEdits(), after.edits)
        assertEquals(setOf("local:/gold"), after.goneCards)
    }

    @Test
    fun aHomeMadeCardWithAFileLeftStays() {
        val edits = LibraryEdits(
            cards = mapOf("gold 16k.dsk" to "local:/gold", "gold 32k.dsk" to "local:/gold"),
            renames = mapOf("local:/gold" to "Gold")
        )
        val after = edits.withoutFiles(listOf("Gold 16K.dsk"))
        assertEquals(LibraryEdits(cards = mapOf("gold 32k.dsk" to "local:/gold"), renames = mapOf("local:/gold" to "Gold")), after.edits)
        assertEquals(emptySet<String>(), after.goneCards)
    }

    @Test
    fun aDownloadsCardStaysWhileOneOfItsFilesIsThere() {
        val edits = LibraryEdits(downloads = mapOf("a.dsk" to "local:/d", "b.dsk" to "local:/d"), renames = mapOf("local:/d" to "D"))
        assertEquals(setOf("local:/d"), edits.withoutFiles(listOf("a.dsk", "b.dsk")).goneCards)
        assertEquals(LibraryEdits(downloads = mapOf("b.dsk" to "local:/d"), renames = mapOf("local:/d" to "D")), edits.withoutFiles(listOf("a.dsk")).edits)
    }

    @Test
    fun bootAndStartAProgramForgetADeletedDisk() {
        val start = StartFile("hop b.dsk", "HOP", FileType("B"))
        val edits = LibraryEdits(
            boots = mapOf("hop" to "hop b.dsk"),
            starts = mapOf("hop" to mapOf("Hop" to start, "Jump" to start.copy(disk = "hop a.dsk")))
        )
        assertEquals(
            LibraryEdits(starts = mapOf("hop" to mapOf("Jump" to start.copy(disk = "hop a.dsk")))),
            edits.withoutFiles(listOf("Hop B.dsk")).edits
        )
    }
}
