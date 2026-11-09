package com.rainbowdev.pocket.library

import com.pocket6502.core.AppleLibrary
import org.junit.Assert.assertEquals
import org.junit.Test

class StartProgramsTest {

    private val programs = AppleLibrary.programs

    /** A DOS 3.3 file, as Apple's reader lists it: startable when DOS can start its type. */
    private fun dos(name: String, type: Char?) = DiskFile(name, type?.let { FileType(it.toString()) }?.takeIf(programs::canStart))

    private val atom = mapOf(
        "Atom 20.dsk" to listOf(
            dos("HELLO", 'A'), dos("OIL BARON", 'A'), dos("SPYS DEMISE", 'B'),
            dos("SB.OBJ", 'B'), dos("SHAPES", 'B'), dos("PUCK", 'I'), dos("NOTES", 'S')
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
    fun rowsNameTheTypeAsCatalogDoesAndWarnForIntegerBasic() {
        val rows = StartPrograms.rows(listOf("Oil Baron", "Puck"), emptyMap(), atom)
        assertEquals("OIL BARON · Applesoft BASIC", rows[0].detail(programs))
        assertEquals("PUCK · Integer BASIC · won't start directly", rows[1].detail(programs))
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
            "a.dsk" to listOf(dos("FROGGER", 'B')),
            "b.dsk" to listOf(dos("FROGGER", 'A'))
        )
        assertEquals(emptyList<StartPrograms.Row>(), StartPrograms.rows(listOf("Frogger"), emptyMap(), two))
    }

    @Test
    fun onlyStartableDos33Files() {
        val dirs = mapOf(
            "p.po" to listOf(DiskFile("CHOPLIFTER", null)),
            "d.dsk" to listOf(dos("NOTES", 'S'), dos("PUCK", 'I'), dos("README", 'T'))
        )
        val rows = StartPrograms.rows(listOf("Choplifter", "Notes", "Puck", "Readme"), emptyMap(), dirs)
        // Integer BASIC is offered (it says LANGUAGE NOT AVAILABLE on a IIe, as on real hardware).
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
            "a.dsk" to listOf(dos("FROGGER", 'B')),
            "b.dsk" to listOf(dos("FROGGER", 'A'))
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
        val dirs = mapOf("r.dsk" to listOf(dos("HELLO", 'A'), dos("SHAPES", 'B'), dos("ROBOTRON", 'B'), dos("ROBOTRON.PIC", 'B')))
        val order = StartPrograms.pickerOrder("Robotron 2084", StartPrograms.startable(dirs)).map { it.file }
        // ROBOTRON is in "ROBOTRON2084"; ROBOTRON.PIC isn't (and doesn't contain it), so it keeps its place.
        assertEquals(listOf("ROBOTRON", "HELLO", "SHAPES", "ROBOTRON.PIC"), order)
    }
}
