package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC at the C64's own speed: a program on a disk,
 * about 30 s for the emulated 1541 to load, loads in far less of our time,
 * as with fast loading on the engine runs flat out while the drive light
 * is on. Most of the 8 s it takes is the C64 starting and typing LOAD.
 */
@Category(PcHostTest::class)
class C64DiskLoadsFastTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aDiskLoadsFasterThanTheC64Would() {
        val program = TestPrograms.program("FROM DISK", Ending.Ready) + ByteArray(PADDING)
        val disk = c64.write("disk.d64", TestMedia.d64("FAST DISK", "FD", listOf(Program("GAME", program))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to disk), speedPercent = OWN_SPEED, fastLoading = true)

        c64.awaitScreen("FROM DISK", timeoutMs = 15_000)
    }

    private companion object {
        const val OWN_SPEED = 100
        /** Bytes after the program, so the load takes the 1541 a while. */
        const val PADDING = 10_000
    }
}
