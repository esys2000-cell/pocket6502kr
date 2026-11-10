package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.RETROK_RETURN
import com.rainbowdev.pocket.libretro.PcHostTest
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** vice-libretro on the PC: a disk given to drive 9 at the start is there, with no swap. */
@Category(PcHostTest::class)
class ViceDriveNineTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aDiskGivenToDriveNineAtTheStartIsThere() {
        val one = Program("ONE", TestPrograms.program("DISK ONE", Ending.Chain("PART2", device = 9)))
        val two = Program("PART2", TestPrograms.program("DISK TWO", Ending.Ready))
        val disk1 = vice.write("Game (Disk 1 of 2).d64", TestMedia.d64("DISK ONE", "D1", listOf(one)))
        val disk2 = vice.write("Game (Disk 2 of 2).d64", TestMedia.d64("DISK TWO", "D2", listOf(two)))
        vice.start(vice.write("game.m3u", twoDrives(disk1, disk2)))

        vice.awaitScreen("PRESS A KEY")
        vice.awaitScreen("DISK ONE")
        vice.press(RETROK_RETURN)
        vice.awaitScreen("DISK TWO")
        vice.awaitScreen("READY.")
    }

    companion object {
        /**
         * A list whose command line starts [eight] and gives drive 9 [nine]:
         * the drive must be switched on (`-drive9type`), and a quoted bare
         * name is what autostarts.
         */
        fun twoDrives(eight: File, nine: File): ByteArray =
            "#COMMAND:-model c64 -drive9type 1542 -9 \"${nine.path}\" \"${eight.path}\"\n${eight.path}\n".toByteArray()
    }
}
