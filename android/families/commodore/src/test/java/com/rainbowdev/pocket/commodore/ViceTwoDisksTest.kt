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
 * vice-libretro on the PC: a game on two disks loads its second part once the second disk is put in drive 8.
 * The disk is already on the game's list, which vice keeps one image per file.
 */
@Category(PcHostTest::class)
class ViceTwoDisksTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun theSecondDiskPutInDuringPlayIsTheOneTheGameLoadsFrom() {
        val one = Program("ONE", TestPrograms.program("DISK ONE", Ending.Chain("PART2")))
        val two = Program("PART2", TestPrograms.program("DISK TWO", Ending.Ready, border = 2, background = 7, noteHz = 660.0))
        vice.write("disk1.d64", TestMedia.d64("DISK ONE", "D1", listOf(one)))
        val disk2 = vice.write("disk2.d64", TestMedia.d64("DISK TWO", "D2", listOf(two)))
        vice.start(vice.write("two-disks.m3u", "disk1.d64\ndisk2.d64\n".toByteArray()))

        vice.awaitScreen("PRESS A KEY")
        vice.awaitScreen("DISK ONE")
        assertEquals(MediaResult.Done, vice.process.insert(disk2.path))
        // The 1541 reads nothing for about 1.8 s after a disk goes in, as a real one does.
        vice.awaitC64Time(2.5)
        vice.press(RETROK_RETURN)
        vice.awaitScreen("DISK TWO")
        vice.awaitScreen("READY.")
    }
}
