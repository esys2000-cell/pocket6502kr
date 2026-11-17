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

/** vice-libretro on the PC: a disk the game's list doesn't hold, put in drive 8 during play, is the one read. */
@Category(PcHostTest::class)
class ViceNewDiskTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aDiskFromOutsideTheListPutInDuringPlayIsTheOneTheGameLoadsFrom() {
        val one = Program("ONE", TestPrograms.program("DISK ONE", Ending.Chain("PART2")))
        val two = Program("PART2", TestPrograms.program("DISK TWO", Ending.Ready))
        val disk1 = vice.write("disk1.d64", TestMedia.d64("DISK ONE", "D1", listOf(one)))
        val disk2 = vice.write("disk2.d64", TestMedia.d64("DISK TWO", "D2", listOf(two)))
        vice.start(disk1)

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
