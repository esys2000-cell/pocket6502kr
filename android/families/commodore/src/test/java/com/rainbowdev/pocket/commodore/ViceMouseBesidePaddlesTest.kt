package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_B
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_1351
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_PADDLES
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC, the 1351 in port 1 beside paddles on a stick
 * in port 2: the mouse moves the 1351 and its button is port 1's alone,
 * as paddles on a stick leave VICE's one mouse to it; port 2's RetroPad
 * fires paddle 1 there.
 */
@Category(PcHostTest::class)
class ViceMouseBesidePaddlesTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun the1351WorksBesidePaddlesOnAStick() {
        val options = mapOf(
            "vice_joyport" to "1", "vice_joyport1_device" to PORT_1351, "vice_joyport2_device" to PORT_PADDLES,
            "vice_paddles_input" to "analog"
        )
        vice.start(vice.write("ports.prg", TestPrograms.program("PORTS", Ending.PotAndPorts)), options)

        val still = eventually(60_000) { pot() }
        vice.process.mouse(16, 0, 0)
        eventually(60_000) { pot()?.takeIf { it != still } }

        vice.process.mouse(0, 0, MOUSE_LEFT)
        vice.awaitScreen("PORTS 16 0 ")
        vice.process.mouse(0, 0, 0)
        vice.awaitScreen("PORTS 0 0 ")
        vice.process.joypad(PADDLES_PAD, 1 shl JOYPAD_B)
        vice.awaitScreen("PORTS 0 4 ")
    }

    /** POTX, the 1351's X, as the program last showed it. */
    private fun pot(): Int? = LINE.find(vice.screen())?.groupValues?.get(1)?.toInt()

    private companion object {
        /** RetroPad 1: the port that isn't vice_joyport's. */
        const val PADDLES_PAD = 1
        /** lr_host.h's LR_MOUSE_LEFT. */
        const val MOUSE_LEFT = 1
        val LINE = Regex("""POT (\d+) +PORTS""")
    }
}
