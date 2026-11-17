package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** vice-libretro on the PC: a tape archive (.t64) starts its program by itself. */
@Category(PcHostTest::class)
class ViceTapeTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aTapeArchiveStartsItsProgram() {
        val program = Program("FROM-TAPE", TestPrograms.program("FROM TAPE", Ending.Ready))
        vice.start(vice.write("tape.t64", TestMedia.t64(program)))

        vice.awaitScreen("FROM TAPE")
        vice.awaitScreen("READY.")
    }
}
