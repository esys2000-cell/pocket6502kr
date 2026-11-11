package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_1351
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_PADDLES
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC, the 1351 in port 1 beside paddles in port 2:
 * paddles reading the mouse take its button from the 1351, and put on a
 * stick during play they give it back.
 */
@Category(PcHostTest::class)
class VicePaddlesInputChangesTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun paddlesPutOnAStickDuringPlayGiveThe1351ItsButtonBack() {
        val onTheMouse = mapOf(
            "vice_joyport" to "1", "vice_joyport1_device" to PORT_1351, "vice_joyport2_device" to PORT_PADDLES,
            "vice_paddles_input" to "mouse"
        )
        vice.start(vice.write("ports.prg", TestPrograms.program("PORTS", Ending.PotAndPorts)), onTheMouse)
        eventually(60_000) { port1() }

        vice.process.mouse(0, 0, MOUSE_LEFT)
        vice.awaitC64Time(0.5)
        assertEquals("the button taken by paddles on the mouse", 0, port1())
        vice.process.mouse(0, 0, 0)
        assertTrue(vice.process.setOptions(onTheMouse + ("vice_paddles_input" to "analog")))
        vice.awaitC64Time(0.5)
        vice.process.mouse(0, 0, MOUSE_LEFT)
        eventually(60_000) { port1()?.takeIf { it == FIRE } }
    }

    /** Port 1's lines as the program last showed them. */
    private fun port1(): Int? = LINE.find(vice.screen())?.groupValues?.get(1)?.toInt()

    private companion object {
        /** lr_host.h's LR_MOUSE_LEFT. */
        const val MOUSE_LEFT = 1
        const val FIRE = 16
        val LINE = Regex("""PORTS (\d+) \d+""")
    }
}
