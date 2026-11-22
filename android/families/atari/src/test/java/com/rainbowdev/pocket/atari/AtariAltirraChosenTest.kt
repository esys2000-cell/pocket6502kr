package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A game that chose the AltirraOS starts on it though the player's Atari
 * ROMs are all in the ROM folder, and keeps Atari BASIC: its prompt is
 * READY (Altirra BASIC's is Ready). The OS read back where the CPU sees it
 * isn't the 800XL's own.
 */
@Category(PcHostTest::class)
class AtariAltirraChosenTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun itBootsTheAltirraOsWithAtariBasic() {
        atari.startBare(AtariModel.XL_800, AtariTestRoms.folder, AS_IN_THE_ROM, os = AtariOs.ALTIRRA)
        atari.awaitScreen("READY")
        assertNotEquals("not Atari's OS at \$D800", AtariTestRoms.tail(AtariRoms.XL_OS, OS_TOP), atari.top(0x10000 - OS_TOP))
        assertEquals("Atari BASIC at \$A000", AtariTestRoms.tail(AtariRoms.BASIC, BASIC_SIZE), (0xA000 until 0xC000).map(atari::peek))
    }

    private companion object {
        const val OS_TOP = 0x2800
        const val BASIC_SIZE = 0x2000
        /** The core's patches to the OS in memory off, as in AtariOwnOsXlTest. */
        val AS_IN_THE_ROM = mapOf("atari800_sioaccel" to "disabled", "atari800_pdevice" to "disabled")
    }
}
