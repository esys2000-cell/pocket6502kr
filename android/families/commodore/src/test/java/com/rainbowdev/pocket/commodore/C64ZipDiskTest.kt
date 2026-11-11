package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a zip's `.d64` in drive 8 starts, and one swaps in. */
@Category(PcHostTest::class)
class C64ZipDiskTest {
    @get:Rule val c64 = C64OnPc()

    private fun game(name: String, says: String) =
        TestMedia.zip("game.d64", TestMedia.d64(name, "ZP", listOf(Program("GAME", TestPrograms.program(says, Ending.Ready)))))

    @Test
    fun aZipOfADiskStartsAndSwapsIn() {
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write("my game.zip", game("ZIP DISK", "ZIP GAME RUNS"))))
        c64.awaitScreen("ZIP GAME RUNS")

        assertEquals(0, c64.engine.insert(C64Slots.DRIVE_8.id, c64.write("other.zip", game("OTHER ZIP", "OTHER")).path))
        c64.awaitC64Time(2.5)
        c64.listDirectory()
        c64.awaitScreen("\"OTHER ZIP")
    }
}
