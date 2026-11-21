package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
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
    fun aGameIsToldOnlyWhatItsOwnMachineIsReadFrom() {
        val two = ProgramReaders(listOf(
            ProgramReaders.Family(OrbModel.CATALOG.groups, listOf(OrbPrograms, GrandPrograms)),
            ProgramReaders.Family(KitModel.CATALOG.groups, emptyList())
        ))
        assertEquals("ORB DOS (.dsk) / GRAND DOS (.gdk)", two.readsFor(OrbModel.MARK_GROUP))
        assertNull("a family that reads no disks names none, not another family's", two.readsFor(KitModel.CATALOG.gamesGroup))
    }

    @Test
    fun twoReadersOfOneExtensionAreRefused() {
        val alsoDsk = object : ProgramReader by GrandPrograms {
            override val extensions = setOf("gdk", "dsk")
        }
        assertThrows(IllegalArgumentException::class.java) { ProgramReaders(listOf(ProgramReaders.Family(OrbModel.CATALOG.groups, listOf(OrbPrograms, alsoDsk)))) }
    }

    @Test
    fun withNoReadersNoDiskIsRead() {
        val none = ProgramReaders(listOf(ProgramReaders.Family(OrbModel.CATALOG.groups, emptyList())))
        assertNull(none.forDisk("Lode.dsk"))
        assertEquals(emptyList<ProgramSuggestion>(), none.suggestions(emptyList()))
    }
}
