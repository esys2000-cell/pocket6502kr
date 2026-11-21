package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * START A PROGRAM on libretro-atari800 on the PC, off a DiskComm `.dcm` in
 * D1: the program named is unpacked off the disk and runs.
 */
@Category(PcHostTest::class)
class AtariStartAProgramFromDcmTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theProgramNamedRunsOffAPackedDisk() {
        val disk = atari.write("pack.dcm", AtariPrograms.dcm(AtariPrograms.dosDisk(listOf(
            "FIRST.COM" to AtariPrograms.xex("THE FIRST ONE"),
            "SECOND.COM" to AtariPrograms.xex("STARTED OFF A PACKED DISK")
        ))))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.D1.id to disk.path), run = AtariStart("SECOND.COM", "Second"))
        atari.awaitScreen("STARTED OFF A PACKED DISK")
    }
}
