package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** libretro-atari800 on the PC boots a disk (.atr) of the test's own: its boot sectors' program runs. */
@Category(PcHostTest::class)
class AtariDiskBootTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theDisksBootProgramRuns() {
        atari.start(atari.write("boot.atr", AtariPrograms.bootDisk("BOOTED FROM DISK")))
        atari.awaitScreen("BOOTED FROM DISK")
    }
}
