package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.RETROK_RETURN
import com.rainbowdev.pocket.libretro.MediaResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC: a disk put in drive 8 during play takes drive 9's
 * out (its `dc_replace_file` detaches every drive), which is why the C64 has
 * no drive 9 (decision C4-b). When this fails after a core update, drive 9
 * can come back.
 */
@Category(PcHostTest::class)
class ViceDriveNineSwapTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aDiskPutInDriveEightEmptiesDriveNine() {
        val one = Program("ONE", TestPrograms.program("DISK ONE", Ending.Chain("PART2", device = 9)))
        val two = Program("PART2", TestPrograms.program("DISK TWO", Ending.Ready))
        val disk1 = vice.write("disk1.d64", TestMedia.d64("DISK ONE", "D1", listOf(one)))
        val disk2 = vice.write("disk2.d64", TestMedia.d64("DISK TWO", "D2", listOf(two)))
        val disk3 = vice.write("disk3.d64", TestMedia.d64("DISK THREE", "D3", listOf(one)))
        vice.start(vice.write("game.m3u", ViceDriveNineTest.twoDrives(disk1, disk2)))

        vice.awaitScreen("PRESS A KEY")
        vice.awaitScreen("DISK ONE")
        assertEquals(MediaResult.Done, vice.process.insert(disk3.path))
        vice.awaitC64Time(2.5)
        vice.press(RETROK_RETURN)
        vice.awaitScreen("FILE NOT FOUND")
    }
}
