package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: a program in drive 8 starts, and leaves the
 * core's drive empty, so a disk goes in during play with no reset. A
 * program put in during play waits for the next start.
 */
@Category(PcHostTest::class)
class C64ProgramInDriveEightTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aProgramStartsAndADiskGoesInAfterIt() {
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write("game.prg", TestPrograms.program("FROM PRG", Ending.Ready))))
        c64.awaitScreen("FROM PRG")
        c64.awaitScreen("READY.")

        // RAM BASIC and LOAD leave alone, which a reset (a power cycle) clears.
        c64.type("POKE $MARK,$MARKED\n")
        val disk = c64.write("disk.d64", TestMedia.d64("LATE DISK", "LD", listOf(Program("LATE", TestPrograms.program("LATE", Ending.Ready)))))
        assertEquals(0, c64.engine.insert(C64Slots.DRIVE_8.id, disk.path))
        // The 1541 reads nothing for about 1.8 s after a disk goes in.
        c64.awaitC64Time(2.5)
        c64.listDirectory()
        c64.awaitScreen("\"LATE DISK")
        assertEquals("the C64 was reset", MARKED, c64.peek(MARK))

        assertEquals(0, c64.engine.eject(C64Slots.DRIVE_8.id))
        assertEquals(0, c64.engine.insert(C64Slots.DRIVE_8.id, c64.write("next.prg", TestPrograms.program("NEXT", Ending.Ready)).path))
        c64.awaitC64Time(2.0)
        assertFalse(c64.screen(), "NEXT" in c64.screen())
        assertEquals("the C64 was reset", MARKED, c64.peek(MARK))
    }

    private companion object {
        const val MARK = 0xC000
        const val MARKED = 7
    }
}
