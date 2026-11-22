package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * START A PROGRAM on libretro-atari800 on the PC, through the disk's own
 * Atari DOS 2.5 (from the user's disk; skipped without): DOS loads the
 * program chosen in place of the disk's AUTORUN.SYS menu, and stays in, so
 * the program reads another file through it.
 */
@Category(PcHostTest::class)
class AtariStartThroughDosTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theProgramChosenRunsInPlaceOfTheMenuAndReadsAFileThroughDos() {
        val note = "NOTE READ THROUGH DOS"
        val disk = atari.write("pack.atr", AtariTestDisks.bootingDos(listOf(
            "AUTORUN.SYS" to AtariPrograms.xex("THE MENU RAN"),
            "READER.COM" to AtariPrograms.dosReader("D:NOTE.TXT", note.length + 1),
            "NOTE.TXT" to note.toByteArray(Charsets.US_ASCII) + 0x9B.toByte()
        )))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.D1.id to disk.path), run = AtariStart("READER.COM", "Reader"))
        atari.awaitScreen(note)
        assertFalse("the menu never ran", "THE MENU RAN" in atari.screen()!!)
    }
}
