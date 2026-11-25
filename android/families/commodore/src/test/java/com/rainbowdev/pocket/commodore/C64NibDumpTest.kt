package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.StartFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: a nibbler dump (`.nib`) runs, and is
 * write-protected, as VICE runs it from a converted copy its saves would be
 * lost with (patch 0009 makes the copy read-only).
 */
@Category(PcHostTest::class)
class C64NibWriteProtectTest {
    @get:Rule val c64 = C64OnPc()

    /** The game on the dump starts; the 1541 refuses a save, rather than the save being lost with the copy. */
    @Test
    fun aDumpRunsAndASaveToItIsRefused() {
        val disk = TestMedia.d64("NIB DISK", "NB", listOf(Program("GAME", TestPrograms.program("NIB GAME RUNS", Ending.Ready))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write("game.nib", TestMedia.nib(disk))))
        c64.awaitScreen("NIB GAME RUNS")
        c64.type("SAVE\"SAVED\",8\n")
        c64.awaitRows("SAVING SAVED", "READY.")
        // INPUT# only runs in a program.
        c64.type("NEW\n10 OPEN15,8,15:INPUT#15,A,B$:PRINTA;B$\nRUN\n")
        c64.awaitScreen(" 26 WRITE PROTECT ON")
    }
}

/** A dump swapped into drive 8 during play goes in, as VICE converts it there too (libretro-dc.c). */
@Category(PcHostTest::class)
class C64NibSwapTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aDumpSwapsIntoDriveEight() {
        val first = TestMedia.d64("FIRST", "FI", listOf(Program("GAME", TestPrograms.program("FIRST RUNS", Ending.Ready))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write("first.d64", first)))
        c64.awaitScreen("FIRST RUNS")

        val dump = TestMedia.nib(TestMedia.d64("NIB SIDE", "NS", listOf(Program("OTHER", TestPrograms.program("OTHER", Ending.Ready)))))
        assertEquals(0, c64.engine.insert(C64Slots.DRIVE_8.id, c64.write("side.nib", dump).path))
        c64.awaitC64Time(2.5)
        c64.listDirectory()
        c64.awaitScreen("\"NIB SIDE")
    }
}

/** START A PROGRAM on a dump: the file it names runs, not the disk's first (patch 0010 keeps the name). */
@Category(PcHostTest::class)
class C64NibStartAProgramTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theProgramNamedOnADumpStarts() {
        val disk = TestMedia.d64("TWO GAMES", "TG", listOf(
            Program("MENU", TestPrograms.program("THE MENU", Ending.Ready)),
            Program("SPY", TestPrograms.program("SPIES RUN", Ending.Ready))
        ))
        val start = C64Programs.start(StartFile("games.nib", "SPY", FileType("PRG")), "SPY")
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write("games.nib", TestMedia.nib(disk))), familyStart = start)
        c64.awaitScreen("SPIES RUN")
        assertFalse(c64.screen(), "THE MENU" in c64.screen())
    }
}
