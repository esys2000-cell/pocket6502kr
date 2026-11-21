package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.ProgramReaders
import com.rainbowdev.pocket.library.ProgramSuggestion
import com.rainbowdev.pocket.library.StartFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The C64's disk reader as the library uses it. */
class C64ProgramsTest {
    private val prg = byteArrayOf(0x01, 0x08, 0, 0)
    private val program = FileType("PRG")

    @Test
    fun onlyAClosedProgramWithANameStarts() {
        val disk = TestMedia.d64("GAMES", "GA", listOf(
            Program("GAME", prg), Program("SCORES", prg, type = 0x81), Program("HALF", prg, type = 0x02),
            Program("", prg)
        ))
        assertEquals(
            listOf(DiskFile("GAME", program), DiskFile("SCORES", null), DiskFile("HALF", null), DiskFile("", null)),
            C64Programs.files("games.d64", disk)
        )
        assertNull(C64Programs.files("games.d64", disk.copyOf(1000)))
    }

    @Test
    fun aProgramStartsByItsNameAsTheCardsProgram() {
        assertTrue(C64Programs.canStart(program))
        assertFalse(C64Programs.canStart(FileType("SEQ")))
        assertEquals("Program", C64Programs.typeLabel(program))
        assertNull(C64Programs.startNote(program))
        assertEquals(C64Start("SPY VS SPY", "Spy vs Spy"), C64Programs.start(StartFile("spy.d64", "SPY VS SPY", program), "Spy vs Spy"))
    }

    @Test
    fun suggestionsAreNamesInTitleCaseWithoutRuledLines() {
        val programs = listOf("SPY VS SPY", "----------", "BOULDER.DASH  2", "X", "SPY  VS SPY").map { DiskFile(it, program) }
        assertEquals(
            listOf(ProgramSuggestion("Spy Vs Spy", "SPY VS SPY"), ProgramSuggestion("Boulder Dash 2", "BOULDER.DASH  2")),
            C64Programs.suggestions(programs)
        )
    }

    @Test
    fun aDataFileIsNoProgram() {
        assertEquals(
            listOf(ProgramSuggestion("Wp Test", "WP TEST")),
            C64Programs.suggestions(listOf(DiskFile("WP TEST", program), DiskFile("WP CHECK", null)))
        )
    }

    @Test
    fun itReadsTheFamilysD64Disks() {
        val readers = ProgramReaders(listOf(ProgramReaders.Family(C64Model.CATALOG.groups, listOf(C64Programs))))
        assertSame(C64Programs, readers.forDisk("Spy vs Spy.D64"))
        assertNull(readers.forDisk("Spy vs Spy.g64"))
        assertEquals(D64Directory.MAX_BYTES, C64Programs.maxBytes)
        assertEquals(16, C64Programs.maxNameLength)
    }
}
