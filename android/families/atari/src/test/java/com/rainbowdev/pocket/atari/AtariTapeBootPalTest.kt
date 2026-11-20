package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [AtariMachine] boots a tape on a PAL 130XE, the default model, at the
 * tape's own speed: the tape runs on the PAL Atari's slower clock, by
 * which its OS times it (patch 0008). On the NTSC one's, as atari800 ran
 * every tape, the OS reads it wrong and stops with BOOT ERROR.
 */
@Category(PcHostTest::class)
class AtariTapeBootPalTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aPalAtariBootsATape() {
        val tape = atari.write("boot.cas", AtariPrograms.bootTape("BOOTED FROM TAPE"))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.TAPE.id to tape.path))
        atari.awaitScreen("BOOTED FROM TAPE")
    }
}
