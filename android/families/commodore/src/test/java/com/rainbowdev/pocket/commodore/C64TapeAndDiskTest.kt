package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: with a disk and a tape in, the disk starts. The
 * tape waits in the datasette, which loads it only once its PLAY is pressed.
 */
@Category(PcHostTest::class)
class C64TapeAndDiskTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theDiskStartsBeforeTheTape() {
        val tape = c64.write("my tape.t64", TestMedia.t64(Program("TAPE-GAME", TestPrograms.program("FROM TAPE", Ending.Ready))))
        val disk = c64.write("disk.d64", TestMedia.d64("DISK", "D1", listOf(Program("GAME", TestPrograms.program("FROM DISK", Ending.Ready)))))
        c64.start(mapOf(C64Slots.TAPE.id to tape, C64Slots.DRIVE_8.id to disk))

        c64.awaitScreen("FROM DISK")
        c64.awaitScreen("READY.")
        c64.awaitC64Time(2.0)
        assertFalse(c64.screen(), "FROM TAPE" in c64.screen())
    }
}
