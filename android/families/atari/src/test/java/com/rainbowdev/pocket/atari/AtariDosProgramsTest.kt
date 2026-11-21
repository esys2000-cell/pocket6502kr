package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.ProgramSuggestion
import com.rainbowdev.pocket.library.StartFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Atari's disk reader: what PROGRAMS ON DISK lists and START A PROGRAM starts ([AtariDosPrograms]). */
class AtariDosProgramsTest {
    private val disk = AtariPrograms.dosDisk(listOf(
        "DOS.SYS" to AtariPrograms.xex("DOS"),
        "STAR_RDR.COM" to AtariPrograms.xex("STAR"),
        "NOTES.TXT" to "HELLO".toByteArray(),
        "MENU.EXE" to AtariPrograms.xex("MENU")
    ))

    @Test
    fun aDosDisksFilesAreListedAndItsBinariesCanStart() {
        val files = AtariDosPrograms.files("Pack.atr", disk)!!
        assertEquals(listOf("DOS.SYS", "STAR_RDR.COM", "NOTES.TXT", "MENU.EXE"), files.map { it.name })
        assertNull("text can't start", files[2].startType)
        assertTrue(files.filter { it.name != "NOTES.TXT" }.all { it.startType != null && AtariDosPrograms.canStart(it.startType!!) })
    }

    @Test
    fun theProgramsOfferedAreTheBinariesButDosOwnWithCleanNames() {
        val files = AtariDosPrograms.files("Pack.atr", disk)!!
        assertEquals(
            listOf(ProgramSuggestion("Star Rdr", "STAR_RDR.COM"), ProgramSuggestion("Menu", "MENU.EXE")),
            AtariDosPrograms.suggestions(files)
        )
    }

    @Test
    fun aBootDiskOrAnUnreadKindListsNothing() {
        assertNull(AtariDosPrograms.files("Boot.atr", AtariPrograms.bootDisk("BOOT")))
        assertNull(AtariDosPrograms.files("Pack.atx", disk))
    }

    @Test
    fun aProgramStartsAsTheAtarisOwnStartAndSaysItRunsWithoutDos() {
        val type = AtariDosPrograms.files("Pack.atr", disk)!!.first { it.name == "MENU.EXE" }.startType!!
        assertEquals(AtariStart("MENU.EXE", "Menu"), AtariDosPrograms.start(StartFile("pack.atr", "MENU.EXE", type), "Menu"))
        assertEquals("Machine code", AtariDosPrograms.typeLabel(type))
        assertTrue(AtariDosPrograms.startNote(type)!!.startsWith("Runs without DOS"))
        assertFalse(AtariDosPrograms.canStart(FileType("TXT")))
    }

    private val dosDisk = AtariPrograms.dosDisk(listOf(
        "DOS.SYS" to AtariPrograms.dosSys(),
        "AUTORUN.SYS" to AtariPrograms.xex("MENU"),
        "GAME.COM" to AtariPrograms.xex("GAME"),
        "HELLO.BAS" to AtariPrograms.basic("HELLO"),
        "SLOTS.TTB" to AtariPrograms.basic("SLOTS")
    ))

    @Test
    fun onADiskWithItsDosMachineCodeStartsThroughItAndSaysNothingMore() {
        val game = AtariDosPrograms.files("Pack.atr", dosDisk)!!.first { it.name == "GAME.COM" }.startType!!
        assertEquals("Machine code", AtariDosPrograms.typeLabel(game))
        assertNull("it runs with DOS in", AtariDosPrograms.startNote(game))
    }

    @Test
    fun aSavedBasicProgramIsListedOnADiskWithItsDos() {
        val files = AtariDosPrograms.files("Pack.atr", dosDisk)!!
        val basic = files.first { it.name == "HELLO.BAS" }.startType!!
        assertEquals("Atari BASIC", AtariDosPrograms.typeLabel(basic))
        assertTrue(AtariDosPrograms.canStart(basic))
        assertNull("Turbo-BASIC's crash in Atari BASIC", files.first { it.name == "SLOTS.TTB" }.startType)
        assertEquals(listOf("Autorun", "Game", "Hello"), AtariDosPrograms.suggestions(files).map { it.title })
    }

    @Test
    fun aBasicProgramOnADiskWithoutDosIsntOffered() {
        val noDos = AtariPrograms.dosDisk(listOf("HELLO.BAS" to AtariPrograms.basic("HELLO")))
        assertNull("BASIC loads it through DOS", AtariDosPrograms.files("Pack.atr", noDos)!!.single().startType)
    }

    @Test
    fun aListedFileOfNoStartTypeIsNeverOffered() {
        assertEquals(emptyList<ProgramSuggestion>(), AtariDosPrograms.suggestions(listOf(DiskFile("README", null))))
    }
}
