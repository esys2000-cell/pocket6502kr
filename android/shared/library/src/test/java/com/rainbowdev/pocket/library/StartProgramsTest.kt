package com.rainbowdev.pocket.library

import org.junit.Assert.assertEquals
import org.junit.Test

class StartProgramsTest {

    private val programs = ORB_READERS

    /** A file as the Orb's reader lists it: startable when the Orb can start its type. */
    private fun orb(name: String, type: Char?) = DiskFile(name, type?.let { FileType(it.toString()) }?.takeIf(OrbPrograms::canStart))

    private val atom = mapOf(
        "Atom 20.dsk" to listOf(
            orb("HELLO", 'A'), orb("OIL BARON", 'A'), orb("SPYS DEMISE", 'B'),
            orb("SB.OBJ", 'B'), orb("SHAPES", 'B'), orb("PUCK", 'I'), orb("NOTES", 'S')
        )
    )

    @Test
    fun catalogTitlesMatchAFileExactly() {
        val rows = StartPrograms.rows(listOf("Oil Baron", "Spy's Demise", "Puck Man"), emptyMap(), atom)
        // "Puck Man" has no file of that name: not offered (no guessing).
        assertEquals(listOf("Oil Baron", "Spy's Demise"), rows.map { it.program })
        assertEquals(StartFile("atom 20.dsk", "OIL BARON", FileType("A")), rows[0].start)
        assertEquals("SPYS DEMISE · Binary", rows[1].detail(programs))
    }

    @Test
    fun rowsNameTheTypeAndWarnWhenAFileWontStartDirectly() {
        val rows = StartPrograms.rows(listOf("Oil Baron", "Puck"), emptyMap(), atom)
        assertEquals("OIL BARON · Orb BASIC", rows[0].detail(programs))
        assertEquals("PUCK · Old BASIC · won't start directly", rows[1].detail(programs))
    }

    @Test
    fun aSavedFileWinsAndFollowsTheDisk() {
        val saved = mapOf("Star Blazer" to StartFile("atom 20.dsk", "SB.OBJ", FileType("B")))
        val rows = StartPrograms.rows(listOf("Star Blazer"), saved, atom)
        assertEquals(listOf(StartFile("atom 20.dsk", "SB.OBJ", FileType("B"))), rows.map { it.start })
        // The file is gone from the disk: not offered.
        val gone = mapOf("Star Blazer" to StartFile("atom 20.dsk", "MISSING", FileType("B")))
        assertEquals(emptyList<StartPrograms.Row>(), StartPrograms.rows(listOf("Star Blazer"), gone, atom))
    }

    @Test
    fun twoFilesWithTheSameNameAreNotGuessed() {
        val two = mapOf(
            "a.dsk" to listOf(orb("FROGGER", 'B')),
            "b.dsk" to listOf(orb("FROGGER", 'A'))
        )
        assertEquals(emptyList<StartPrograms.Row>(), StartPrograms.rows(listOf("Frogger"), emptyMap(), two))
    }

    @Test
    fun onlyStartableFiles() {
        val dirs = mapOf(
            "p.po" to listOf(DiskFile("CHOPLIFTER", null)),
            "d.dsk" to listOf(orb("NOTES", 'S'), orb("PUCK", 'I'), orb("README", 'T'))
        )
        val rows = StartPrograms.rows(listOf("Choplifter", "Notes", "Puck", "Readme"), emptyMap(), dirs)
        // A file that won't start directly is still offered: its row says so.
        assertEquals(listOf("Puck" to FileType("I"), "Readme" to FileType("T")), rows.map { it.program to it.start.type })
    }

    private val files = StartPrograms.startable(atom)

    @Test
    fun eachTitleSaysHowItFindsItsFile() {
        val oil = StartFile("atom 20.dsk", "OIL BARON", FileType("A"))
        // Saved (moved across or linked): kept whatever the title is called.
        assertEquals(StartPrograms.Link.Saved(oil), StartPrograms.link("Oil Baron (1982)", oil, files))
        // Its name only.
        assertEquals(StartPrograms.Link.ByName(oil), StartPrograms.link("Oil Baron", null, files))
        // Nothing of that name.
        assertEquals(StartPrograms.Link.None, StartPrograms.link("Robotron 2084", null, files))
        // A saved file that's gone from the disk.
        val gone = StartFile("atom 20.dsk", "MISSING", FileType("B"))
        assertEquals(StartPrograms.Link.Gone(gone), StartPrograms.link("Star Blazer", gone, files))
    }

    @Test
    fun twoFilesOfOneNameAskToChoose() {
        val two = StartPrograms.startable(mapOf(
            "a.dsk" to listOf(orb("FROGGER", 'B')),
            "b.dsk" to listOf(orb("FROGGER", 'A'))
        ))
        val link = StartPrograms.link("Frogger", null, two)
        assertEquals(2, (link as StartPrograms.Link.Several).files.size)
    }

    @Test
    fun aLinkedTitleIsOfferedEvenWhenItsNameMatchesNothing() {
        val sb = StartFile("atom 20.dsk", "SB.OBJ", FileType("B"))
        val rows = StartPrograms.rows(listOf("Robotron 2084"), mapOf("Robotron 2084" to sb), atom)
        assertEquals(listOf(sb), rows.map { it.start })
    }

    @Test
    fun thePickerPutsCloseNamesFirstAndPicksNothing() {
        val dirs = mapOf("r.dsk" to listOf(orb("HELLO", 'A'), orb("SHAPES", 'B'), orb("ROBOTRON", 'B'), orb("ROBOTRON.PIC", 'B')))
        val order = StartPrograms.pickerOrder("Robotron 2084", StartPrograms.startable(dirs)).map { it.file }
        // ROBOTRON is in "ROBOTRON2084"; ROBOTRON.PIC isn't (and doesn't contain it), so it keeps its place.
        assertEquals(listOf("ROBOTRON", "HELLO", "SHAPES", "ROBOTRON.PIC"), order)
    }

    @Test
    fun bootsQuestionNamesAProgramAsTheCardsProgramsDo() {
        val choices = listOf(
            StartPrograms.Row("Oil baron", StartFile("atom 20.dsk", "OIL BARON", FileType("A"))),
            StartPrograms.Row("Hello", StartFile("atom 20.dsk", "HELLO", FileType("A")))
        )
        val saved = mapOf("Black Gold" to StartFile("atom 20.dsk", "OIL BARON", FileType("A")))
        assertEquals(
            "the card's own name where it has one, the reader's where it hasn't",
            listOf("Black Gold", "Hello"),
            StartPrograms.bootRows(choices, listOf("Black Gold"), saved, atom).map { it.program }
        )
        assertEquals("with no programs set up, the reader's names", listOf("Oil baron", "Hello"),
            StartPrograms.bootRows(choices, emptyList(), emptyMap(), atom).map { it.program })
    }
}

