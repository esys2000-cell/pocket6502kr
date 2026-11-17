package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: with a program and a disk in, the program starts, and drive 8 has the disk for it. */
@Category(PcHostTest::class)
class C64ProgramAndDiskTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theProgramStartsWithTheDiskInDriveEight() {
        val program = c64.write("game.prg", TestPrograms.program("FROM PRG", Ending.Ready))
        val disk = c64.write("data.d64", TestMedia.d64("DATA DISK", "DD", listOf(Program("DISK GAME", TestPrograms.program("FROM DISK", Ending.Ready)))))
        c64.start(mapOf(C64Slots.PROGRAM.id to program, C64Slots.DRIVE_8.id to disk))
        c64.awaitScreen("FROM PRG")
        c64.awaitScreen("READY.")
        c64.listDirectory()
        c64.awaitScreen("\"DATA DISK")
    }
}
