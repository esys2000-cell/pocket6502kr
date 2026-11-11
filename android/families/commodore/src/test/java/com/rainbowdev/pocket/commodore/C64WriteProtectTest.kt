package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.WriteProtectResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: WRITE PROTECT on drive 8 during play. The 1541
 * refuses a save while it's on and takes one once it's off, and the working
 * copy is never made read-only.
 */
@Category(PcHostTest::class)
class C64WriteProtectTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theDriveRefusesASaveOnlyWhileProtected() {
        val disk = c64.write("game.d64", TestMedia.d64("DISK", "D1", listOf(Program("GAME", TestPrograms.program("GAME RUNS", Ending.Ready)))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to disk))
        c64.awaitScreen("GAME RUNS")
        val protect = c64.engine.capabilities.writeProtect!!
        // Clears the screen, then shows the 1541's status: INPUT# only runs in a program.
        c64.type("NEW\n10 PRINTCHR$(147);:OPEN15,8,15:INPUT#15,A,B$:PRINTA;B$:CLOSE15\n")

        assertEquals(WriteProtectResult.Set, protect.set(C64Slots.DRIVE_8.id, true))
        c64.type("SAVE\"ONE\",8\n")
        c64.awaitRows("SAVING ONE", "READY.")
        c64.type("RUN\n")
        c64.awaitScreen(" 26 WRITE PROTECT ON")
        assertTrue("the working copy stays writable", disk.canWrite())

        assertEquals(WriteProtectResult.Set, protect.set(C64Slots.DRIVE_8.id, false))
        c64.type("SAVE\"TWO\",8\n")
        c64.awaitRows("SAVING TWO", "READY.")
        c64.type("RUN\n")
        c64.awaitScreen(" 0 OK")
    }
}
