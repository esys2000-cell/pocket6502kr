package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_B
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_JOYSTICK
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_NOTHING
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.STICK
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC, a device given to each port: with nothing in
 * port 2 its RetroPad reaches nothing, and a joystick plugged in there
 * reads the fire still held.
 */
@Category(PcHostTest::class)
class ViceEmptyPortTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun nothingInPort2ReadsNothingUntilAJoystickGoesIn() {
        val empty = mapOf("vice_joyport" to "2", "vice_joyport1_device" to PORT_JOYSTICK, "vice_joyport2_device" to PORT_NOTHING)
        vice.start(vice.write("joystick.prg", TestPrograms.program("JOYSTICK", Ending.Joystick)), empty)
        vice.awaitScreen("JOY 0 ")

        vice.process.joypad(STICK, 1 shl JOYPAD_B)
        vice.awaitC64Time(0.5)
        vice.awaitScreen("JOY 0 ")
        assertTrue(vice.process.setOptions(empty + ("vice_joyport2_device" to PORT_JOYSTICK)))
        vice.awaitScreen("JOY 16 ")
    }
}
