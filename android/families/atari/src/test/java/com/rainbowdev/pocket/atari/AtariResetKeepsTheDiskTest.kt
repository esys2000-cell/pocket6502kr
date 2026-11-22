package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.MediaResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The core's reset (SYS → RESET) restarts the Atari with the disk that's in
 * drive 1 now, as switching it off and on does, not the list's first:
 * tools/patches/atari800-libretro/0004.
 */
@Category(PcHostTest::class)
class AtariResetKeepsTheDiskTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aResetBootsTheDiskSwappedIn() {
        atari.start(atari.write("one.atr", AtariPrograms.bootDisk("DISK ONE")))
        atari.awaitScreen("DISK ONE")
        val two = atari.write("two.atr", AtariPrograms.bootDisk("DISK TWO"))
        assertEquals("the core takes the disk during play", MediaResult.Done, atari.process.insert(two.path))
        atari.process.reset()
        atari.awaitScreen("DISK TWO")
    }
}
