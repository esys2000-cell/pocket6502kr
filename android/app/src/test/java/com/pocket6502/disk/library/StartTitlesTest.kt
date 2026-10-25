package com.pocket6502.disk.library

import com.pocket6502.disk.library.DiskDirectory.Entry
import org.junit.Assert.assertEquals
import org.junit.Test

class StartTitlesTest {

    private fun dos(name: String, type: Char?) = Entry(name, type, dos33 = true)

    private val atom = mapOf(
        "Atom 20.dsk" to listOf(
            dos("HELLO", 'A'), dos("OIL BARON", 'A'), dos("SPYS DEMISE", 'B'),
            dos("SB.OBJ", 'B'), dos("SHAPES", 'B'), dos("PUCK", 'I'), dos("NOTES", 'S')
        )
    )

    @Test
    fun catalogTitlesMatchAFileExactly() {
        val rows = StartTitles.rows(listOf("Oil Baron", "Spy's Demise", "Puck Man"), emptyMap(), atom)
        // "Puck Man" has no file of that name: not offered (no guessing).
        assertEquals(listOf("Oil Baron", "Spy's Demise"), rows.map { it.title })
        assertEquals(StartFile("atom 20.dsk", "OIL BARON", 'A'), rows[0].start)
        assertEquals("SPYS DEMISE · machine code", rows[1].detail)
    }

    @Test
    fun aSavedFileWinsAndFollowsTheDisk() {
        val saved = mapOf("Star Blazer" to StartFile("atom 20.dsk", "SB.OBJ", 'B'))
        val rows = StartTitles.rows(listOf("Star Blazer"), saved, atom)
        assertEquals(listOf(StartFile("atom 20.dsk", "SB.OBJ", 'B')), rows.map { it.start })
        // The file is gone from the disk: not offered.
        val gone = mapOf("Star Blazer" to StartFile("atom 20.dsk", "MISSING", 'B'))
        assertEquals(emptyList<StartTitles.Row>(), StartTitles.rows(listOf("Star Blazer"), gone, atom))
    }

    @Test
    fun twoFilesWithTheSameNameAreNotGuessed() {
        val two = mapOf(
            "a.dsk" to listOf(dos("FROGGER", 'B')),
            "b.dsk" to listOf(dos("FROGGER", 'A'))
        )
        assertEquals(emptyList<StartTitles.Row>(), StartTitles.rows(listOf("Frogger"), emptyMap(), two))
    }

    @Test
    fun onlyStartableDos33Files() {
        val dirs = mapOf(
            "p.po" to listOf(Entry("CHOPLIFTER", null, dos33 = false)),
            "d.dsk" to listOf(dos("NOTES", 'S'), dos("PUCK", 'I'), dos("README", 'T'))
        )
        val rows = StartTitles.rows(listOf("Choplifter", "Notes", "Puck", "Readme"), emptyMap(), dirs)
        // Integer BASIC is offered (it says LANGUAGE NOT AVAILABLE on a IIe, as on real hardware).
        assertEquals(listOf("Puck" to 'I', "Readme" to 'T'), rows.map { it.title to it.start.type })
    }
}
