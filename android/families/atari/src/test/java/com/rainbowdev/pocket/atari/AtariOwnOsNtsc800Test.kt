package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * With every one of the player's Atari ROMs in the ROM folder, the core picks
 * the model's own: OS B on an American 400/800, and Atari BASIC rev C, whose prompt is READY
 * (Altirra BASIC's is Ready). Each ROM is read back from where the CPU sees
 * it, with the core's own patches to the OS off.
 */
@Category(PcHostTest::class)
class AtariOwnOsNtsc800Test {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun itBootsOnItsOwnOsAndAtariBasic() {
        atari.startBare(AtariModel.ORIGINAL_800_NTSC, AtariTestRoms.folder, AS_IN_THE_ROM)
        atari.awaitScreen("READY")
        assertEquals("the OS's last 10K, at \$D800", AtariTestRoms.tail(AtariRoms.OS_B, OS_TOP), atari.top(0x10000 - OS_TOP))
        assertEquals("BASIC, at \$A000", AtariTestRoms.tail(AtariRoms.BASIC, BASIC_SIZE), (0xA000 until 0xC000).map(atari::peek))
    }

    private companion object {
        /** Every model's OS ends with 10K at \$D800–\$FFFF, all ROM. */
        const val OS_TOP = 0x2800
        const val BASIC_SIZE = 0x2000
        /** The core's patches to the OS in memory off (its fast SIO, its H: device), so the OS is as in the file. */
        val AS_IN_THE_ROM = mapOf("atari800_sioaccel" to "disabled", "atari800_pdevice" to "disabled")
    }
}
