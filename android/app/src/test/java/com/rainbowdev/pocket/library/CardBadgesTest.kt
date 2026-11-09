package com.rainbowdev.pocket.library

import com.pocket6502.core.AppleModel
import org.junit.Assert.assertEquals
import org.junit.Test

class CardBadgesTest {

    private fun game(disks: Int = 1, programs: List<String> = emptyList(), iigs: Boolean = false, hardDisk: Boolean = false) =
        LibraryGame(
            id = "g", title = "Game", subtitle = null, tags = emptyList(),
            disks = (1..disks).map { LibraryDisk("disk$it.po", null, null, boot = it == 1, present = true) },
            contains = programs, group = if (iigs) AppleModel.IIGS_GROUP else AppleModel.APPLE_II_GROUP,
            groupSure = true, inCatalog = true,
            bootDisk = "disk1.po", bootSure = true, missingBootLabel = null, isHardDisk = hardDisk
        )

    private fun labels(game: LibraryGame, drive: String?) = CardBadges.lengths(game, drive).map { it.labels }

    @Test
    fun aIigsGameInADriveWithManyDisksHasThreeLengths() {
        assertEquals(
            listOf(
                listOf("IN D1", "IIgs", "10 DISKS"),
                listOf("D1", "IIgs", "10 DSKS"),
                listOf("D1", "IIgs", "10")
            ),
            labels(game(disks = 10, iigs = true), "D1")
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
        assertEquals(listOf(listOf("HD")), labels(game(hardDisk = true), null))
        assertEquals(listOf(listOf("IN HD", "HD"), listOf("HD", "HD")), labels(game(hardDisk = true), "HD"))
        assertEquals(listOf(emptyList<String>()), labels(game(), null))
    }

    @Test
    fun theLongestThatFitsIsShown() {
        val sets = listOf("IN D1 IIgs 10 DISKS", "D1 IIgs 10 DSKS", "D1 IIgs 10")
        assertEquals("IN D1 IIgs 10 DISKS", sets.longestThatFits(100) { it.length })
        assertEquals("D1 IIgs 10 DSKS", sets.longestThatFits(16) { it.length })
        assertEquals("D1 IIgs 10", sets.longestThatFits(10) { it.length })
        // Nothing fits: the shortest.
        assertEquals("D1 IIgs 10", sets.longestThatFits(3) { it.length })
    }
}
