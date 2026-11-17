package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.MediaResult
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC: with a `#COMMAND:` line, the core's reset runs
 * that line again, starting the game's first disk, not the one in drive 8
 * now. So [C64Machine.resetStartsMedia] is false, and RESET starts a new machine.
 */
@Category(PcHostTest::class)
class ViceResetTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aResetStartsTheFirstDiskAgain() {
        val a = vice.write("a.d64", TestMedia.d64("DISK A", "DA", listOf(Program("A", TestPrograms.program("DISK A", Ending.Ready)))))
        val b = vice.write("b.d64", TestMedia.d64("DISK B", "DB", listOf(Program("B", TestPrograms.program("DISK B", Ending.Ready)))))
        vice.start(vice.write("game.m3u", "#COMMAND:-model c64 \"${a.path}\"\n${a.path}\n".toByteArray()))
        vice.awaitScreen("DISK A")
        vice.awaitScreen("READY.")
        assertEquals(MediaResult.Done, vice.process.insert(b.path))
        vice.awaitC64Time(2.5)

        val before = vice.jiffies()
        vice.process.reset()
        eventually { vice.jiffies().takeIf { it < before } }
        vice.awaitScreen("DISK A")
        vice.awaitScreen("READY.")
        assertFalse(vice.screen(), "DISK B" in vice.screen())
    }
}
