package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** vice-libretro on the PC: a datasette recording (.tap) loads through the KERNAL's own tape loader. */
@Category(PcHostTest::class)
class ViceTapeRecordingTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aTapeRecordingLoadsAtTapeSpeedAndStartsItsProgram() {
        val program = Program("FROM-TAPE", TestPrograms.program("FROM TAPE", Ending.Ready))
        vice.start(vice.write("tape.tap", TestMedia.tap(program)))

        // About 35 s of the C64's time, as a real datasette takes.
        vice.awaitScreen("FROM TAPE", timeoutMs = 180_000)
        vice.awaitScreen("READY.")
    }
}
