package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a zip's `.prg` in the program slot starts. */
@Category(PcHostTest::class)
class C64ZipProgramTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aZipOfAProgramStarts() {
        val zip = TestMedia.zip("game.prg", TestPrograms.program("ZIPPED PRG", Ending.Ready))
        c64.start(mapOf(C64Slots.PROGRAM.id to c64.write("my game.zip", zip)))

        c64.awaitScreen("ZIPPED PRG")
        c64.awaitScreen("READY.")
    }
}
