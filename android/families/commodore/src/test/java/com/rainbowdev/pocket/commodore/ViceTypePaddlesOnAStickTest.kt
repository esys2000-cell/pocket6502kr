package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_B
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC, paddles put in port 1 by vice_joyport_type, on
 * a stick: RetroPad 0's stick turns both, so RetroPad 1 isn't paddle 2's
 * ("Paddles (Split)") but the joystick's in port 2.
 */
@Category(PcHostTest::class)
class ViceTypePaddlesOnAStickTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun retroPad1IsTheOtherPortsJoystick() {
        val options = mapOf("vice_joyport" to "1", "vice_joyport_type" to "2", "vice_paddles_input" to "analog")
        vice.start(vice.write("joystick.prg", TestPrograms.program("JOYSTICK", Ending.Joystick)), options)
        vice.awaitScreen("JOY 0 ")

        vice.process.joypad(OTHER_PAD, 1 shl JOYPAD_B)
        vice.awaitScreen("JOY 16 ")
    }

    private companion object {
        /** RetroPad 1: the port that isn't vice_joyport's. */
        const val OTHER_PAD = 1
    }
}
