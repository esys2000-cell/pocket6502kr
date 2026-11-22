package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [AtariMachine] boots a tape on the 800XL with Atari's own OS (the
 * player's ROMs), as it does on AltirraOS's. Atari's XL OS decides on the
 * tape at its second look at START, at frame 70, later than AltirraOS's
 * OSes or Atari's OS B: START is held until the OS beeps for the tape, as a
 * player holds it (patch 0001), not for a time.
 */
@Category(PcHostTest::class)
class AtariTapeBootOwnXlTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun atarisOwnXlOsBootsATape() {
        val tape = atari.write("boot.cas", AtariPrograms.bootTape("BOOTED FROM TAPE"))
        atari.startGame(AtariModel.XL_800, mapOf(AtariSlots.TAPE.id to tape.path), roms = AtariTestRoms.folder)
        atari.awaitScreen("BOOTED FROM TAPE")
    }
}
