package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * START A PROGRAM on libretro-atari800 on the PC: the program named is taken
 * off D1's DOS 2 disk and runs, not the disk's first.
 */
@Category(PcHostTest::class)
class AtariStartAProgramTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theProgramNamedRunsOffTheDisk() {
        val disk = atari.write("pack.atr", AtariPrograms.dosDisk(listOf(
            "FIRST.COM" to AtariPrograms.xex("THE FIRST ONE"),
            "SECOND.COM" to AtariPrograms.xex("STARTED OFF THE DISK")
        )))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.D1.id to disk.path), run = AtariStart("SECOND.COM", "Second"))
        atari.awaitScreen("STARTED OFF THE DISK")
    }
}
