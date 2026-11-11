package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a zip's `.t64` in the tape deck starts its program. */
@Category(PcHostTest::class)
class C64ZipTapeTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aZipOfATapeStartsItsProgram() {
        val zip = TestMedia.zip("game.t64", TestMedia.t64(Program("TAPE-GAME", TestPrograms.program("ZIPPED TAPE", Ending.Ready))))
        c64.start(mapOf(C64Slots.TAPE.id to c64.write("my tape.zip", zip)))

        c64.awaitScreen("ZIPPED TAPE")
        c64.awaitScreen("READY.")
    }
}
