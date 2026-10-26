package com.pocket6502.disk.library

import com.pocket6502.disk.library.DiskDirectory.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** PROGRAMS ON DISK's list: each program keeps its file however it's edited. */
class ProgramsEditorTest {

    private val oil = StartFile("atom.dsk", "OIL BARON", 'A')
    private val spy = StartFile("atom.dsk", "SPYS DEMISE", 'B')
    private val sb = StartFile("atom.dsk", "SB.OBJ", 'B')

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
        val files = DiskFiles.Listed(listOf("Puck"), mapOf("Puck" to StartFile("atom.dsk", "PUCK", 'I')))
        val e = editor().addFromDisk("Puck", files)
        assertEquals(StartFile("atom.dsk", "PUCK", 'I'), e.rows.last().file)
        assertEquals("already on the card", emptyList<String>(), e.notOnCard(files))
    }

    @Test
    fun notOnCardIgnoresCase() {
        val files = DiskFiles.Listed(listOf("OIL BARON", "Puck"))
        assertEquals(listOf("Puck"), editor().notOnCard(files))
        assertEquals(emptyList<String>(), editor().notOnCard(DiskFiles.Reading))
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
        val read = DisksRead.from(listOf(
            "Atom.dsk" to Entry("OIL BARON", 'A', dos33 = true),
            "Atom.dsk" to Entry("NOTES", 'T', dos33 = true),
            "Atom.dsk" to Entry("SHAPES", 'S', dos33 = true)
        ))
        val files = read.files as DiskFiles.Listed
        assertEquals(StartFile("atom.dsk", "OIL BARON", 'A'), files.sources.values.firstOrNull { it.file == "OIL BARON" })
        assertTrue("S files can't be started", read.startable.none { it.file == "SHAPES" })
        assertEquals(DiskFiles.Unreadable, DisksRead.from(emptyList()).files)
    }
}
