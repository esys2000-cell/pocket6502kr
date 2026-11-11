package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_B
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_JOYSTICK
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_PADDLES
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC, paddles reading a position (VICE's axis mode):
 * the left stick of their port's RetroPad is where paddle 1 (across) and
 * paddle 2 (down) are turned to, and its fire is paddle 1's.
 */
@Category(PcHostTest::class)
class ViceAbsolutePaddlesTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun theLeftStickSetsThePaddlesPositionsAndFiresPaddle1() {
        val options = mapOf(
            "vice_joyport" to "1", "vice_joyport1_device" to PORT_PADDLES, "vice_joyport2_device" to PORT_JOYSTICK,
            "vice_paddles_input" to "analog"
        )
        vice.start(vice.write("paddles.prg", TestPrograms.program("PADDLES", Ending.Paddles)), options)

        vice.process.analog(PADDLES_PAD, LEFT_STICK, stick(100), stick(200))
        vice.awaitScreen("PADDLES 100 200 FIRE 0 ")
        vice.process.analog(PADDLES_PAD, LEFT_STICK, stick(0), stick(255))
        vice.awaitScreen("PADDLES 0 255 FIRE 0 ")
        vice.process.joypad(PADDLES_PAD, 1 shl JOYPAD_B)
        vice.awaitScreen("PADDLES 0 255 FIRE 4 ")
        vice.process.joypad(PADDLES_PAD, 0)
        vice.awaitScreen("PADDLES 0 255 FIRE 0 ")
    }

    private companion object {
        /** RetroPad 0: the port vice_joyport names. */
        const val PADDLES_PAD = 0
        /** libretro.h's RETRO_DEVICE_INDEX_ANALOG_LEFT. */
        const val LEFT_STICK = 0

        /** The stick's place for a paddle turned to [position] (0 to 255): -32768 to 32767, which the core takes back by its top byte. */
        fun stick(position: Int) = position * 257 - 32768
    }
}
