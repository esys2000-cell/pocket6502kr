package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a zip's disk is write-protected, since its saves would have nowhere to go. */
@Category(PcHostTest::class)
class C64ZipWriteProtectTest {
    @get:Rule val c64 = C64OnPc()

    /** The 1541 says so, rather than the game's save being lost with the unpacked copy. */
    @Test
    fun aSaveToAZipsDiskIsRefused() {
        val disk = TestMedia.d64("ZIP DISK", "ZP", listOf(Program("GAME", TestPrograms.program("ZIP GAME RUNS", Ending.Ready))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write("game.zip", TestMedia.zip("game.d64", disk))))
        c64.awaitScreen("ZIP GAME RUNS")
        c64.type("SAVE\"SAVED\",8\n")
        c64.awaitRows("SAVING SAVED", "READY.")
        // INPUT# only runs in a program.
        c64.type("NEW\n10 OPEN15,8,15:INPUT#15,A,B$:PRINTA;B$\nRUN\n")
        c64.awaitScreen(" 26 WRITE PROTECT ON")
    }
}
