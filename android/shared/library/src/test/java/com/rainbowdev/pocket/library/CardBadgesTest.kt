package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Test

class CardBadgesTest {

    private fun game(disks: Int = 1, programs: List<String> = emptyList(), grand: Boolean = false,
                     kind: MediaKind? = MediaKind.FLOPPY) =
        LibraryGame(
            id = "g", title = "Game", subtitle = null, tags = emptyList(),
            disks = (1..disks).map { LibraryDisk("disk$it.po", null, null, boot = it == 1, present = true) },
            contains = programs, group = if (grand) OrbModel.GRAND_GROUP else OrbModel.MARK_GROUP,
            groupSure = true, inCatalog = true,
            bootDisk = "disk1.po", bootSure = true, missingBootLabel = null, bootKind = kind
        )

    private fun labels(game: LibraryGame, drive: String?) = CardBadges.lengths(game, drive).map { it.labels }

    @Test
    fun aGrandGameInADriveWithManyDisksHasThreeLengths() {
        assertEquals(
            listOf(
                listOf("IN D1", "Grand", "10 DISKS"),
                listOf("D1", "Grand", "10 DSKS"),
                listOf("D1", "Grand", "10")
            ),
            labels(game(disks = 10, grand = true), "D1")
        )
    }

    @Test
    fun aCompilationCountsItsPrograms() {
        val badges = CardBadges.lengths(game(programs = (1..12).map { "P$it" }), "D2")
        assertEquals(listOf("12 PROGRAMS", "12 PROG", "12"), badges.map { it.count })
        assertEquals(true, badges.all { it.countsPrograms })
    }

    /** Lengths that come out the same are listed once. */
    @Test
    fun sameLengthsAreListedOnce() {
        assertEquals(listOf(listOf("HD")), labels(game(kind = MediaKind.HARD_DISK), null))
        assertEquals(listOf(listOf("IN HD", "HD"), listOf("HD", "HD")), labels(game(kind = MediaKind.HARD_DISK), "HD"))
        assertEquals(listOf(emptyList<String>()), labels(game(), null))
    }

    /** A game that isn't on floppies says what it's on, in place of its disk count. */
    @Test
    fun aGameOffFloppiesShowsItsKind() {
        assertEquals("TAPE", CardBadges.lengths(game(disks = 3, kind = MediaKind.TAPE), null).first().count)
        assertEquals("CART", CardBadges.lengths(game(kind = MediaKind.CARTRIDGE), null).first().count)
        assertEquals("3 DISKS", CardBadges.lengths(game(disks = 3, kind = null), null).first().count)
    }

    @Test
    fun theLongestThatFitsIsShown() {
        val sets = listOf("IN D1 Grand 10 DISKS", "D1 Grand 10 DSKS", "D1 Grand 10")
        assertEquals("IN D1 Grand 10 DISKS", sets.longestThatFits(100) { it.length })
        assertEquals("D1 Grand 10 DSKS", sets.longestThatFits(16) { it.length })
        assertEquals("D1 Grand 10", sets.longestThatFits(10) { it.length })
        // Nothing fits: the shortest.
        assertEquals("D1 Grand 10", sets.longestThatFits(3) { it.length })
    }
}
