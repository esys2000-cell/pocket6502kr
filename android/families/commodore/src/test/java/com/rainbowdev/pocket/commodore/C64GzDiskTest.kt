package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** [C64Machine] on the PC: a `.d64.gz` in drive 8 starts, and one swaps in, as the `.d64` it holds. */
@Category(PcHostTest::class)
class C64GzDiskTest {
    @get:Rule val c64 = C64OnPc()

    private fun gz(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()

    @Test
    fun aGzOfADiskStartsAndSwapsIn() {
        val game = TestMedia.d64("GZ DISK", "GZ", listOf(Program("GAME", TestPrograms.program("GZ GAME RUNS", Ending.Ready))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write("my game.d64.gz", gz(game))))
        c64.awaitScreen("GZ GAME RUNS")

        val other = TestMedia.d64("OTHER GZ", "OG", listOf(Program("OTHER", TestPrograms.program("OTHER", Ending.Ready))))
        assertEquals(0, c64.engine.insert(C64Slots.DRIVE_8.id, c64.write("other.d64.gz", gz(other)).path))
        c64.awaitC64Time(2.5)
        c64.listDirectory()
        c64.awaitScreen("\"OTHER GZ")
    }
}
