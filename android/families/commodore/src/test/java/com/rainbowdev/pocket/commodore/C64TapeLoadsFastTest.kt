package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.FastLoading
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC at the C64's own speed: a datasette recording,
 * about 35 s of the C64's time to load ([ViceTapeRecordingTest]), loads in
 * far less of ours, as the engine runs its first load flat out while the
 * tape light is on.
 * The KERNAL's pause after FOUND stops the motor, so it alone takes the
 * C64's own time: about 12 s of the 18 s the load takes.
 */
@Category(PcHostTest::class)
class C64TapeLoadsFastTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aTapeRecordingLoadsFasterThanTheC64Would() {
        val tape = c64.write("tape.tap", TestMedia.tap(Program("FROM-TAPE", TestPrograms.program("FROM TAPE", Ending.Ready))))
        c64.start(mapOf(C64Slots.TAPE.id to tape), speedPercent = OWN_SPEED, fastLoading = FastLoading.FIRST_LOAD)

        c64.awaitScreen("FROM TAPE", timeoutMs = 25_000)
    }

    private companion object {
        const val OWN_SPEED = 100
    }
}
