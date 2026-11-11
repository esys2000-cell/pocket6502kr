package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_B
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_RIGHT
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_JOYSTICK
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_PADDLES
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC, a device given to each port: paddles in port 1
 * turn with the mouse, and the joystick in port 2 (RetroPad 1) moves and
 * fires as a joystick alone, turning neither paddle, as on a real C64.
 */
@Category(PcHostTest::class)
class ViceStickBesidePaddlesTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun theStickInPort2WorksBesidePaddlesInPort1() {
        val options = mapOf("vice_joyport" to "1", "vice_joyport1_device" to PORT_PADDLES, "vice_joyport2_device" to PORT_JOYSTICK)
        vice.start(vice.write("paddle.prg", TestPrograms.program("PADDLE", Ending.PotAndJoystick)), options)

        val still = eventually(60_000) { pots() }
        vice.process.mouse(40, 0, 0)
        eventually(60_000) { pots()?.takeIf { it.first != still.first } }

        hold(JOYPAD_B)
        vice.awaitScreen("JOY 16 ")
        hold(JOYPAD_RIGHT)
        vice.awaitScreen("JOY 8 ")
        vice.awaitC64Time(0.5)
        assertEquals("paddle 2 stays where it was", still.second, pots()?.second)
        hold()
        vice.awaitScreen("JOY 0 ")
    }

    /** POTX and POTY, port 1's paddles, as the program last showed them. */
    private fun pots(): Pair<Int, Int>? = LINE.find(vice.screen())?.destructured?.let { (x, y) -> x.toInt() to y.toInt() }

    private fun hold(vararg buttons: Int) = vice.process.joypad(PORT_2_PAD, buttons.fold(0) { bits, b -> bits or (1 shl b) })

    private companion object {
        /** RetroPad 1: the port that isn't vice_joyport's. */
        const val PORT_2_PAD = 1
        val LINE = Regex("""POT (\d+) (\d+) +JOY""")
    }
}
