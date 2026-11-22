package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * libretro-atari800 on the PC boots a DiskComm `.dcm` in D1, packed as the
 * tests pack one ([AtariPrograms.dcm]): the core unpacks the same bytes
 * [AtariDcm] does, and its boot sectors' program runs.
 */
@Category(PcHostTest::class)
class AtariDcmBootTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aPackedDiskBoots() {
        val disk = atari.write("boot.dcm", AtariPrograms.dcm(AtariPrograms.bootDisk("BOOTED FROM A PACKED DISK")))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.D1.id to disk.path))
        atari.awaitScreen("BOOTED FROM A PACKED DISK")
    }
}
