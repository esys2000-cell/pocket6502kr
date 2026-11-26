package com.rainbowdev.pocket.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The PROGRAMS screen's list: each program keeps its file however it's edited. */
class ProgramsEditorTest {

    private val oil = StartFile("atom.dsk", "OIL BARON", FileType("A"))
    private val spy = StartFile("atom.dsk", "SPYS DEMISE", FileType("B"))
    private val sb = StartFile("atom.dsk", "SB.OBJ", FileType("B"))

    private fun editor() = ProgramsEditor.open(
        listOf("Oil Baron", "Spy's Demise", "Star Blazer"),
        mapOf("Oil Baron" to oil, "Star Blazer" to sb)
    )

    @Test
    fun openGivesEachProgramItsSavedFile() {
        val e = editor()
        assertEquals(listOf(oil, null, sb), e.rows.map { it.file })
        assertFalse("nothing edited yet", e.changed)
    }

    @Test
    fun movingAProgramTakesItsFileAlong() {
        val e = editor().move(2, 0)
        assertEquals(listOf("Star Blazer", "Oil Baron", "Spy's Demise"), e.names)
        assertEquals(listOf(sb, oil, null), e.rows.map { it.file })
        assertTrue(e.changed)
    }

    @Test
    fun removingAProgramDropsOnlyItsFile() {
        val e = editor().remove(0)
        assertEquals(listOf("Spy's Demise", "Star Blazer"), e.names)
        assertEquals(listOf(null, sb), e.rows.map { it.file })
    }

    @Test
    fun renamingKeepsTheFile() {
        val e = editor().rename(2, "Star Blazer (1981)")
        assertEquals(sb, e.rows[2].file)
        assertEquals("Star Blazer (1981)", e.rows[2].name)
    }

    @Test
    fun linkSetsTheFileOfThatProgramOnly() {
        val e = editor().link(1, spy)
        assertEquals(listOf(oil, spy, sb), e.rows.map { it.file })
    }

    @Test
    fun addSkipsBlanksRepeatsAndAFullList() {
        val e = editor()
        assertSame(e, e.add("   "))
        assertSame("same name, any case", e, e.add("oil baron"))
        val full = ProgramsEditor.open((1..ProgramsEditor.MAX_PROGRAMS).map { "P$it" }, emptyMap())
        assertTrue(full.full)
        assertSame(full, full.add("One more"))
        val added = e.add("  Puck  ")
        assertEquals("Puck", added.names.last())
        assertNull(added.rows.last().file)
    }

    @Test
    fun namesAreCutToTheLimit() {
        val long = "x".repeat(ProgramsEditor.MAX_NAME_LENGTH + 10)
        assertEquals(ProgramsEditor.MAX_NAME_LENGTH, editor().add(long).names.last().length)
        assertEquals(ProgramsEditor.MAX_NAME_LENGTH, editor().rename(0, long).names[0].length)
    }

    @Test
    fun outOfRangeChangesDoNothing() {
        val e = editor()
        assertSame(e, e.move(0, 9))
        assertSame(e, e.remove(-1))
        assertSame(e, e.link(5, spy))
    }

    @Test
    fun aFileFromTheDiskBringsItsFile() {
        val files = DiskFiles.Listed(listOf("Puck"), mapOf("Puck" to StartFile("atom.dsk", "PUCK", FileType("I"))))
        val e = editor().addFromDisk("Puck", files)
        assertEquals(StartFile("atom.dsk", "PUCK", FileType("I")), e.rows.last().file)
        assertEquals("already on the card", emptyList<String>(), e.notOnCard(files, listOf(StartFile("atom.dsk", "PUCK", FileType("I")))))
    }

    @Test
    fun notOnCardIgnoresCase() {
        val files = DiskFiles.Listed(listOf("OIL BARON", "Puck"))
        assertEquals(listOf("Puck"), editor().notOnCard(files, emptyList()))
    }

    // Albert's Arcade 1: the card says "Beach Head", the disk's file is BEACH-HEAD.
    private val beach = StartFile("albert.dsk", "BEACH-HEAD", FileType("B"))
    private val westward = StartFile("albert.dsk", "WESTWARD HO", FileType("B"))
    private val albert = DiskFiles.Listed(
        listOf("Beach-head", "Westward Ho"),
        mapOf("Beach-head" to beach, "Westward Ho" to westward)
    )

    @Test
    fun aFileFoundByNameIsNotOfferedAgain() {
        val e = ProgramsEditor.open(listOf("Beach Head"), emptyMap())
        assertTrue(e.linkOf(0, listOf(beach, westward)) is StartPrograms.Link.ByName)
        assertEquals(listOf("Westward Ho"), e.notOnCard(albert, listOf(beach, westward)))
    }

    @Test
    fun aPickedFileIsNotOfferedAgainWhateverTheProgramIsCalled() {
        val e = ProgramsEditor.open(listOf("Sandy Shores"), emptyMap()).link(0, beach)
        assertEquals(listOf("Westward Ho"), e.notOnCard(albert, listOf(beach, westward)))
    }

    @Test
    fun aGoneFileIsOfferedAgain() {
        // The program's saved file isn't on the disk any more: the disk's own file is free.
        val e = ProgramsEditor.open(listOf("Sandy Shores"), mapOf("Sandy Shores" to StartFile("old.dsk", "BEACH-HEAD", FileType("B"))))
        assertEquals(listOf("Beach-head", "Westward Ho"), e.notOnCard(albert, listOf(beach, westward)))
    }

    @Test
    fun aNameTwoFilesMatchIsNotOfferedAgain() {
        // NIGHT DRIVER on both disks: the program's ! is where one is picked.
        val d1 = StartFile("disk1.dsk", "NIGHT DRIVER", FileType("B"))
        val d2 = StartFile("disk2.dsk", "NIGHT DRIVER", FileType("B"))
        val files = DiskFiles.Listed(listOf("Night Driver"), mapOf("Night Driver" to d1))
        val e = ProgramsEditor.open(listOf("Night Driver"), emptyMap())
        assertTrue(e.linkOf(0, listOf(d1, d2)) is StartPrograms.Link.Several)
        assertEquals(emptyList<String>(), e.notOnCard(files, listOf(d1, d2)))
    }

    @Test
    fun aDiskThatCantStartFilesComparesNamesTheSameWay() {
        // Files with no start type are listed, but none can be started, so there are no links.
        val files = DiskFiles.Listed(listOf("Beach-head", "Bruce Lee"))
        val e = ProgramsEditor.open(listOf("Beach Head"), emptyMap())
        assertEquals(listOf("Bruce Lee"), e.notOnCard(files, emptyList()))
    }

    @Test
    fun addRefusesTheSameProgramWrittenDifferently() {
        val e = ProgramsEditor.open(listOf("Beach Head"), emptyMap())
        assertSame(e, e.add("Beach-head"))
        assertSame(e, e.add("BEACHHEAD"))
        assertSame(e, e.addFromDisk("Beach-head", albert))
        assertEquals(listOf("Beach Head", "Beach Head II"), e.add("Beach Head II").names)
    }

    @Test
    fun namesWithNoLettersOrDigitsCompareAsTyped() {
        assertTrue(ProgramsEditor.sameProgram("???", "???"))
        assertFalse(ProgramsEditor.sameProgram("???", "!!!"))
        assertFalse(ProgramsEditor.sameProgram("???", "Puck"))
    }

    @Test
    fun saveKeepsFilesByNameAndNoEditForTheCatalogsList() {
        val e = editor().link(1, spy)
        val saved = e.toSave(catalog = listOf("Oil Baron", "Spy's Demise", "Star Blazer"))
        assertNull("the catalog's own list: no edit kept", saved.programs)
        assertEquals(mapOf("Oil Baron" to oil, "Spy's Demise" to spy, "Star Blazer" to sb), saved.files)
        val renamed = editor().rename(0, "  Oil Baron II ").toSave(catalog = emptyList())
        assertEquals(listOf("Oil Baron II", "Spy's Demise", "Star Blazer"), renamed.programs)
        assertEquals(oil, renamed.files["Oil Baron II"])
    }

    @Test
    fun blankProgramsAreNotSaved() {
        val saved = editor().rename(1, "  ").toSave(catalog = emptyList())
        assertEquals(listOf("Oil Baron", "Star Blazer"), saved.programs)
    }

    @Test
    fun disksReadSuggestsAndRemembersStartableFiles() {
        val read = DisksRead.from(listOf("Atom.dsk"), mapOf("Atom.dsk" to listOf(
            DiskFile("OIL BARON", FileType("A")),
            DiskFile("NOTES", FileType("T")),
            DiskFile("SHAPES", null)
        )), ORB_READERS)
        val files = read.files as DiskFiles.Listed
        assertEquals(StartFile("atom.dsk", "OIL BARON", FileType("A")), files.sources.values.firstOrNull { it.file == "OIL BARON" })
        assertTrue("a file with no start type can't be started", read.startable.none { it.file == "SHAPES" })
    }

    @Test
    fun aDiskThatCantBeReadSaysWhatItWasReadAs() {
        assertEquals(DiskFiles.Unreadable("ORB DOS"), DisksRead.from(listOf("Atom.dsk"), emptyMap(), ORB_READERS).files)
    }

    @Test
    fun aDiskReadWithNothingToOfferSaysSoNotThatItCantBeRead() {
        assertEquals("an empty disk", DiskFiles.NothingToStart,
            DisksRead.from(listOf("Atom.dsk"), mapOf("Atom.dsk" to emptyList()), ORB_READERS).files)
    }

    @Test
    fun aCardWithNoDiskItsMachineReadsSaysWhatItIsReadFromOnly() {
        assertEquals("a tape: the disks the Orb's own readers read", DiskFiles.NotRead(".dsk or .gdk"),
            DisksRead.from(listOf("Atom.tap"), emptyMap(), ORB_READERS).files)
    }
}
