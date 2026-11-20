package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A disk game on the 800XL with Atari's own OS boots with BASIC switched
 * out, as holding OPTION at power-on does. Atari's XL OS reads OPTION at its
 * first look at the console keys, and START at its second, a second later
 * ([AtariTapeBootOwnXlTest]): OPTION's hold mustn't end with START's.
 */
@Category(PcHostTest::class)
class AtariBasicOffOwnXlTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun atarisOwnXlOsSwitchesBasicOutForADiskGame() {
        val disk = atari.write("boot.atr", AtariPrograms.bootDisk("BOOTED FROM DISK"))
        atari.startGame(AtariModel.XL_800, mapOf(AtariSlots.D1.id to disk.path), roms = AtariTestRoms.folder)
        atari.awaitScreen("BOOTED FROM DISK")
        assertNotEquals("BASICF: the OS switched BASIC out", 0, atari.peek(BASICF))
    }

    private companion object {
        /** The XL OS's note of BASIC: 0 while it's in, not 0 once switched out. */
        const val BASICF = 0x3F8
    }
}
