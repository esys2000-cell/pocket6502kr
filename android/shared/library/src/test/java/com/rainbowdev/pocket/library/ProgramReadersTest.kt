package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.OrbStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** A family's disk readers, each disk read by its extension's ([ProgramReaders]). */
class ProgramReadersTest {
    private val readers = ORB_READERS
    private val orbFile = StartFile("atom.dsk", "PUCK", FileType("I"))
    private val grandFile = StartFile("jumpman.gdk", "JUMPMAN", FileType("PRG"))

    @Test
    fun eachDiskIsReadByTheReaderOfItsExtension() {
        assertSame(OrbPrograms, readers.forDisk("Atom.DSK"))
        assertSame(GrandPrograms, readers.forDisk("jumpman.gdk"))
        assertNull(readers.forDisk("games.hdv"))
    }

    @Test
    fun whatIsAskedAboutAFileGoesToItsDisksReader() {
        assertEquals("Old BASIC", readers.typeLabel(orbFile))
        assertEquals("Program", readers.typeLabel(grandFile))
        assertEquals("Old BASIC needs its language loaded first.", readers.startNote(orbFile))
        assertNull(readers.startNote(grandFile))
        assertEquals(OrbStart("Grand: Jumpman"), readers.start(grandFile, "Jumpman"))
    }

    @Test
    fun aTypeStartsOnlyOnItsOwnDiskSystem() {
        assertTrue(readers.canStart(grandFile))
        assertFalse(readers.canStart(grandFile.copy(disk = "atom.dsk")))
        assertFalse(readers.canStart(orbFile.copy(disk = "games.hdv")))
    }

    @Test
    fun eachDiskSystemSuggestsItsOwnDisksFiles() {
        val read = listOf(
            "jumpman.gdk" to DiskFile("JUMPMAN", FileType("PRG")),
            "atom.dsk" to DiskFile("OIL BARON", FileType("A"))
        )
        assertEquals(
            listOf(ProgramSuggestion("JUMPMAN", "JUMPMAN"), ProgramSuggestion("Oil Baron", "OIL BARON")),
            readers.suggestions(read)
        )
    }

    @Test
    fun theDisksReadersAreThoseOfTheDisksThatHaveOne() {
        assertEquals(listOf(OrbPrograms), readers.forDisks(listOf("a.dsk", "b.dsk")))
        assertEquals(listOf(GrandPrograms, OrbPrograms), readers.forDisks(listOf("b.gdk", "games.hdv", "a.dsk")))
        assertEquals(emptyList<ProgramReader>(), readers.forDisks(listOf("games.hdv")))
    }

    @Test
    fun whatTheyReadIsTheirDiskFilesAsASentenceNamesThem() {
        assertEquals(".dsk or .gdk", readers.reads)
        assertEquals(".kit", KIT_READERS.reads)
        assertNull("none read: nothing to name", ProgramReaders(emptyList()).reads)
    }

    @Test
    fun twoReadersOfOneExtensionAreRefused() {
        val alsoDsk = object : ProgramReader by GrandPrograms {
            override val extensions = setOf("gdk", "dsk")
        }
        assertThrows(IllegalArgumentException::class.java) { ProgramReaders(listOf(OrbPrograms, alsoDsk)) }
    }

    @Test
    fun withNoReadersNoDiskIsRead() {
        val none = ProgramReaders(emptyList())
        assertNull(none.forDisk("Lode.dsk"))
        assertEquals(emptyList<ProgramSuggestion>(), none.suggestions(emptyList()))
    }

    @Test
    fun bootStartsADiskAsItIsUnlessItsReaderSaysToAskWhich() {
        val files = listOf(DiskFile("PUCK", FileType("A")), DiskFile("MAN", FileType("A")), DiskFile("NOTES", null))
        assertNull("every reader so far: BOOT starts the disk", readers.bootChoices("Atom.dsk", files))
        val asking = object : ProgramReader by OrbPrograms {
            override fun bootChoices(files: List<DiskFile>) = files.filter { it.startType != null }.map { ProgramSuggestion(it.name.lowercase(), it.name) }
        }
        val rows = ProgramReaders(listOf(asking)).bootChoices("Atom.DSK", files)!!
        assertEquals(listOf("puck", "man"), rows.map { it.program })
        assertEquals("each start as START A PROGRAM's", StartFile("atom.dsk", "PUCK", FileType("A")), rows.first().start)
    }

    @Test
    fun startAProgramsNoteIsEachDiskSystemsOwnOnce() {
        val orbStarts = listOf(StartFile("atom.dsk", "PUCK", FileType("A")), StartFile("bobs.dsk", "MAN", FileType("A")))
        assertEquals("once for its disks, in its system's words", listOf(ProgramReader.SKIPS_THE_MENU), readers.directStartNotes(orbStarts))
        val silent = object : ProgramReader by OrbPrograms {
            override val directStartNote: String? = null
        }
        assertEquals("a system with nothing to say says nothing", emptyList<String>(), ProgramReaders(listOf(silent)).directStartNotes(orbStarts))
    }
}

