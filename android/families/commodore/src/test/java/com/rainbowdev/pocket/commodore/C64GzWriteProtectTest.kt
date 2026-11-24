package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/**
 * [C64Machine] on the PC: a SAVE to a `.d64.gz` in drive 8. Given the `.gz`,
 * VICE answers 00, OK, but writes into a copy of its own, and the save is
 * lost; given its disk unpacked and read-only ([com.rainbowdev.pocket.libretro.PackedDisks]),
 * the 1541 answers 26, WRITE PROTECT ON, and the `.gz` is as it was.
 */
@Category(PcHostTest::class)
class C64GzWriteProtectTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aSaveToAGzDiskIsRefusedNotLost() {
        val d64 = TestMedia.d64("DISK", "D1", listOf(Program("GAME", TestPrograms.program("GAME RUNS", Ending.Ready))))
        val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(d64) } }.toByteArray()
        val disk = c64.write("game.d64.gz", packed)
        c64.start(mapOf(C64Slots.DRIVE_8.id to disk))
        c64.awaitScreen("GAME RUNS")
        // Clears the screen, then shows the 1541's status: INPUT# only runs in a program.
        c64.type("NEW\n10 PRINTCHR$(147);:OPEN15,8,15:INPUT#15,A,B$:PRINTA;B$:CLOSE15\n")
        c64.type("SAVE\"ONE\",8\n")
        c64.awaitRows("SAVING ONE", "READY.")
        c64.type("RUN\n")
        c64.awaitScreen(" 26 WRITE PROTECT ON")
        assertArrayEquals("the .gz as it was", packed, disk.readBytes())
    }
}
