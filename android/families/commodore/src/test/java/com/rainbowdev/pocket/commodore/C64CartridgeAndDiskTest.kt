package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: a cartridge starts itself, with drive 8's disk put
 * in but not started; another disk swapped in leaves the cartridge in.
 */
@Category(PcHostTest::class)
class C64CartridgeAndDiskTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theCartridgeStartsAndDriveEightHasTheDisk() {
        val cartridge = c64.write("my cartridge.crt", TestMedia.crt("CARTRIDGE OK", startsBasic = true))
        val disk = c64.write("my disk.d64", TestMedia.d64("CART DISK", "CD", listOf(Program("GAME", TestPrograms.program("DISK GAME", Ending.Ready)))))
        c64.start(mapOf(C64Slots.CARTRIDGE.id to cartridge, C64Slots.DRIVE_8.id to disk))

        c64.awaitScreen("CARTRIDGE OK")
        c64.awaitScreen("READY.")
        c64.listDirectory()
        c64.awaitScreen("\"CART DISK")
        c64.awaitScreen("\"GAME")

        val other = c64.write("other.d64", TestMedia.d64("OTHER DISK", "OD", listOf(Program("OTHER", TestPrograms.program("OTHER", Ending.Ready)))))
        assertEquals(0, c64.engine.insert(C64Slots.DRIVE_8.id, other.path))
        c64.awaitC64Time(2.5)
        c64.listDirectory()
        c64.awaitScreen("\"OTHER DISK")
        // The cartridge's CBM80 signature is at $8004 while it's in.
        c64.type("PRINT PEEK(32772)\n")
        c64.awaitLine(" 195")
    }
}
