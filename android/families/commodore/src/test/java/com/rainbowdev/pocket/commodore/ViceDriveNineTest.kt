package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.RETROK_RETURN
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** vice-libretro on the PC: with two drives on, a list's second disk is in drive 9 from the start. */
@Category(PcHostTest::class)
class ViceDriveNineTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun theListsSecondDiskIsInDriveNineWithNoSwap() {
        val one = Program("ONE", TestPrograms.program("DISK ONE", Ending.Chain("PART2", device = 9)))
        val two = Program("PART2", TestPrograms.program("DISK TWO", Ending.Ready))
        vice.write("disk1.d64", TestMedia.d64("DISK ONE", "D1", listOf(one)))
        vice.write("disk2.d64", TestMedia.d64("DISK TWO", "D2", listOf(two)))
        vice.start(
            vice.write("two-drives.m3u", "disk1.d64\ndisk2.d64\n".toByteArray()),
            options = mapOf("vice_floppy_multidrive" to "enabled")
        )

        vice.awaitScreen("PRESS A KEY")
        vice.awaitScreen("DISK ONE")
        vice.press(RETROK_RETURN)
        vice.awaitScreen("DISK TWO")
        vice.awaitScreen("READY.")
    }
}
