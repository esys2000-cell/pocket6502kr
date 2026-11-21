package com.rainbowdev.pocket.atari

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Atari DOS 2's files on a disk image ([AtariDos], [AtariDiskImage]): disks of the test's own, then the user's. */
class AtariDosTest {
    private val hello = AtariPrograms.xex("HELLO")
    // More than a sector, so its chain has several links.
    private val notes = ByteArray(300) { ('A'.code + it % 26).toByte() }

    private fun disk(bytes: ByteArray, name: String = "disk.atr") = requireNotNull(AtariDiskImage.of(name, bytes)) { "not an image" }

    private fun readsBack(image: AtariDiskImage) {
        val entries = requireNotNull(AtariDos.entries(image)) { "a DOS 2 disk has a directory" }
        assertEquals(listOf("HELLO.COM", "NOTES"), entries.map { it.name })
        val (program, text) = entries.map { requireNotNull(AtariDos.read(image, it)) { "${it.name} reads" } }
        assertArrayEquals(hello, program)
        assertArrayEquals(notes, text)
        assertTrue("a DOS binary is a program", AtariDos.isProgram(program))
        assertFalse("text isn't", AtariDos.isProgram(text))
    }

    @Test
    fun aSingleDensityDisksFilesReadBackWhole() {
        readsBack(disk(AtariPrograms.dosDisk(listOf("HELLO.COM" to hello, "NOTES" to notes))))
    }

    @Test
    fun aDoubleDensityDisksFilesReadBackWhole() {
        readsBack(disk(AtariPrograms.dosDisk(listOf("HELLO.COM" to hello, "NOTES" to notes), sectorSize = 256)))
    }

    @Test
    fun aMyDosDisksSixteenBitLinksAreFollowed() {
        readsBack(disk(AtariPrograms.dosDisk(listOf("HELLO.COM" to hello, "NOTES" to notes), wideLinks = true)))
    }

    @Test
    fun anXfdIsTheSameSectorsWithoutTheHeader() {
        val atr = AtariPrograms.dosDisk(listOf("HELLO.COM" to hello, "NOTES" to notes))
        readsBack(disk(atr.copyOfRange(16, atr.size), "disk.xfd"))
    }

    @Test
    fun aBootDiskHasNoDirectoryToList() {
        assertNull(AtariDos.entries(disk(AtariPrograms.bootDisk("BOOTED"))))
    }

    @Test
    fun aSectorOfAnotherFileEndsTheRead() {
        val bytes = AtariPrograms.dosDisk(listOf("HELLO.COM" to hello, "NOTES" to notes))
        val image = disk(bytes)
        val notesEntry = AtariDos.entries(image)!!.last()
        // NOTES's first sector claims to be file 0's: a chain that isn't the file's own.
        val linkAt = 16 + 3 * 128 + (notesEntry.first - 4) * 128 + 125
        bytes[linkAt] = (bytes[linkAt].toInt() and 0x03).toByte()
        assertNull(AtariDos.read(disk(bytes), notesEntry))
    }

    @Test
    fun otherKindsOfFileArentImages() {
        assertNull(AtariDiskImage.of("game.atx", AtariPrograms.dosDisk(emptyList())))
        assertNull(AtariDiskImage.of("game.atr", ByteArray(400)))
    }

    @Test
    fun aSavedBasicProgramIsKnownByItsHeader() {
        assertTrue(AtariDos.isBasic(AtariPrograms.basic("HELLO")))
        assertFalse("a binary", AtariDos.isBasic(hello))
        assertFalse("text", AtariDos.isBasic(notes))
        assertFalse("cut short", AtariDos.isBasic(AtariPrograms.basic("HELLO").let { it.copyOf(it.size - 1) }))
    }

        // The user's own disks (roms/atari8/unpacked): skipped without.

    @Test
    fun aDos25EnhancedDensityDiskListsItsProgramsAndData() {
        val image = disk(AtariTestDisks.bytes("Elite - Firebird Edition [V1.01].atr"))
        val entries = requireNotNull(AtariDos.entries(image))
        val byName = entries.associateBy { it.name }
        assertTrue(AtariDos.isProgram(AtariDos.read(image, byName.getValue("AUTORUN.SYS"))!!))
        assertFalse("DOS.SYS is DOS, loaded by the boot, not a binary", AtariDos.isProgram(AtariDos.read(image, byName.getValue("DOS.SYS"))!!))
        for (entry in entries) {
            assertNotNull("${entry.name}'s chain reads", AtariDos.read(image, entry))
        }
    }

    @Test
    fun aSingleDensityDisksOneProgramReadsWhole() {
        val image = disk(AtariTestDisks.bytes("Spectrum Gem.atr"))
        val entry = AtariDos.entries(image)!!.single()
        assertEquals("AUTO", entry.name)
        assertEquals(643, entry.sectors)
        assertTrue(AtariDos.isProgram(AtariDos.read(image, entry)!!))
    }

    @Test
    fun aFileFlaggedForSixteenBitLinksReadsPastSector1023sReach() {
        val image = disk(AtariTestDisks.bytes("Marian.atr"))
        val entry = AtariDos.entries(image)!!.single()
        assertTrue("MyDOS's flag", entry.wideLinks)
        assertTrue(AtariDos.isProgram(AtariDos.read(image, entry)!!))
    }

    @Test
    fun anEmptyDosDiskListsNothingButIsADosDisk() {
        assertEquals(emptyList<AtariDos.Entry>(), AtariDos.entries(disk(AtariTestDisks.bytes("Wordex Double.atr"))))
    }

    @Test
    fun commercialBootDisksHaveNoDirectory() {
        for (name in listOf("Winter Games.atr", "DoomA8.atr", "Dimo's Castle.atr", "Tass Times in Tonetown _ side A.atr")) {
            assertNull("$name boots: its sectors 361 on aren't a directory", AtariDos.entries(disk(AtariTestDisks.bytes(name))))
        }
    }
}
