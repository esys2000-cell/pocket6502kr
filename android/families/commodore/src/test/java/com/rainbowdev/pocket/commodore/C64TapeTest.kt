package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a tape alone starts its program, with the core's disk list empty. */
@Category(PcHostTest::class)
class C64TapeTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aTapeAloneStartsItsProgram() {
        val tape = c64.write("my tape.t64", TestMedia.t64(Program("TAPE-GAME", TestPrograms.program("FROM TAPE", Ending.Ready))))
        c64.start(mapOf(C64Slots.TAPE.id to tape))

        c64.awaitScreen("FROM TAPE")
        c64.awaitScreen("READY.")
    }
}
