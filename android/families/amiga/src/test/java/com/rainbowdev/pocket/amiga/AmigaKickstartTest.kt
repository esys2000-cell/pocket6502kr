package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * PUAE on the PC starts the A500 on the Kickstart in its system folder
 * under the name it gives the model (kick34005.A500), not on its built-in
 * AROS: exec.library is version 34, Kickstart 1.3's.
 */
@Category(PcHostTest::class)
class AmigaKickstartTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun theA500StartsOnTheKickstartInItsSystemFolder() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        amiga.start(AmigaModel.A500, amiga.disk("speedball2.adf"))
        assertEquals("Kickstart 1.3's exec.library", KICKSTART_13_EXEC, amiga.execVersion())
    }

    private companion object {
        const val KICKSTART_13_EXEC = 34
    }
}
