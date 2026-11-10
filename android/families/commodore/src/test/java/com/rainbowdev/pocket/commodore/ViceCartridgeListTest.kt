package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.MediaResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC: given a `#COMMAND:` line and an empty list, the
 * core lists the cartridge itself, so a disk put in during play takes the
 * cartridge out, resetting the C64. So [C64Machine] swaps nothing then.
 */
@Category(PcHostTest::class)
class ViceCartridgeListTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aDiskPutInTakesALoneCartridgeOut() {
        val cartridge = vice.write("cart.crt", TestMedia.crt("CARTRIDGE OK", startsBasic = true))
        val disk = vice.write("disk.d64", TestMedia.d64("DISK", "D1", listOf(Program("GAME", TestPrograms.program("GAME", Ending.Ready)))))
        vice.start(vice.write("game.m3u", "#COMMAND:-model c64 -cartcrt \"${cartridge.path}\"\n".toByteArray()))
        vice.awaitScreen("CARTRIDGE OK")

        assertEquals(MediaResult.Done, vice.process.insert(disk.path))
        vice.awaitScreen("**** COMMODORE 64 BASIC V2 ****")
    }
}
