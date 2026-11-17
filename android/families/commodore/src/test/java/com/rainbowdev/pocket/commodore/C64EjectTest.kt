package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: the disk a game started with comes out of drive 8, leaving it empty. */
@Category(PcHostTest::class)
class C64EjectTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theStartsDiskComesOut() {
        val disk = c64.write("disk.d64", TestMedia.d64("DISK", "D1", listOf(Program("GAME", TestPrograms.program("LOADED", Ending.Ready)))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to disk))
        c64.awaitScreen("LOADED")
        c64.awaitScreen("READY.")

        assertEquals(c64.engine.lastError(), 0, c64.engine.eject(C64Slots.DRIVE_8.id))
        c64.awaitC64Time(2.5)
        c64.type("LOAD\"$\",8\n")
        c64.awaitScreen("?FILE NOT FOUND")
    }
}
