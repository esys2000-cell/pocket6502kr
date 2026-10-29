package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZipUnpackTest {
    private val scruplesZip = "A Question of Scruples (4am crack).zip"

    /** The real entries of Asimov's games/board/A Question of Scruples (4am crack).zip. */
    private val scruplesEntries = listOf(
        "A Question of Scruples (4am crack)/",
        "A Question of Scruples (4am crack)/A Question of Scruples (4am crack) - Disk A (Program Disk).dsk",
        "A Question of Scruples (4am crack)/A Question of Scruples (4am crack) - Disk B (Questions Disk).dsk",
        "A Question of Scruples (4am crack)/A Question of Scruples (4am crack).txt"
    )

    @Test
    fun onlyTheDisksAreSavedWithoutTheZipsFolders() {
        assertEquals(
            listOf(
                "A Question of Scruples (4am crack) - Disk A (Program Disk).dsk",
                "A Question of Scruples (4am crack) - Disk B (Questions Disk).dsk"
            ),
            ZipUnpack.diskNames(scruplesEntries)
        )
    }

    @Test
    fun everyDiskTypeCountsAndOtherFilesDont() {
        val names = listOf("a.DSK", "b.do", "c.po", "d.nib", "e.woz", "f.2mg", "g.2img", "readme.txt", "cover.png", "h.hdv")
        assertEquals(listOf("a.DSK", "b.do", "c.po", "d.nib", "e.woz", "f.2mg", "g.2img"), ZipUnpack.diskNames(names))
    }

    @Test
    fun aZipWithNoDiskHasNothingToUnpack() {
        assertTrue(ZipUnpack.diskNames(listOf("docs/", "docs/manual.pdf", "readme.txt")).isEmpty())
    }

    @Test
    fun aNameThatComesTwiceIsSavedOnceAndHiddenFilesAreLeftOut() {
        val names = listOf("side1/game.dsk", "side2/GAME.dsk", "__MACOSX/._game.dsk", "game2.dsk")
        assertEquals(listOf("game.dsk", "game2.dsk"), ZipUnpack.diskNames(names))
    }

    @Test
    fun clashesIgnoreCase() {
        val disks = listOf("Disk A.dsk", "Disk B.dsk")
        assertEquals(listOf("Disk B.dsk"), ZipUnpack.clashes(disks, listOf("disk b.DSK", "other.dsk")))
        assertTrue(ZipUnpack.clashes(disks, emptyList()).isEmpty())
    }

    @Test
    fun theRowLeavesOutWhatTheDiskSharesWithTheZip() {
        assertEquals(
            "Disk A (Program Disk).dsk",
            ZipUnpack.shortName("A Question of Scruples (4am crack) - Disk A (Program Disk).dsk", scruplesZip)
        )
        assertEquals("side2.dsk", ZipUnpack.shortName("karateka_side2.dsk", "karateka.zip"))
    }

    @Test
    fun theWholeNameWhenNothingIsShared() {
        val long = "Ultima V - Warriors of Destiny (Origin Systems) - Disk 3 of 4 (Britannia).dsk"
        assertEquals(long, ZipUnpack.shortName(long, "ultima5.zip"))
    }

    @Test
    fun theWholeNameWhenOnlyTheExtensionWouldBeLeft() {
        assertEquals("Karateka.dsk", ZipUnpack.shortName("Karateka.dsk", "Karateka.zip"))
        assertEquals("Karateka -.dsk", ZipUnpack.shortName("Karateka -.dsk", "Karateka.zip"))
    }

    @Test
    fun onlyZipsAreUnpacked() {
        assertTrue(ZipUnpack.isZip("game.ZIP"))
        assertFalse(ZipUnpack.isZip("game.dsk"))
        assertFalse(ZipUnpack.isZip("game.gz"))
    }
}
