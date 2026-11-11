package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_1351
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_JOYSTICK
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC, a device given to each port: the 1351 moved
 * from port 2 to port 1 during play reads the mouse there, though VICE
 * refuses it in port 1 while port 2 still holds it.
 */
@Category(PcHostTest::class)
class ViceDeviceMovesTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun the1351MovedToPort1ReadsTheMouseThere() {
        val inPort2 = mapOf("vice_joyport" to "2", "vice_joyport1_device" to PORT_JOYSTICK, "vice_joyport2_device" to PORT_1351)
        vice.start(vice.write("pot.prg", TestPrograms.program("POT", Ending.PotAndJoystick)), inPort2)
        eventually(60_000) { pot() }

        assertTrue(vice.process.setOptions(mapOf("vice_joyport" to "1", "vice_joyport1_device" to PORT_1351, "vice_joyport2_device" to PORT_JOYSTICK)))
        vice.awaitC64Time(0.5)
        val still = eventually(60_000) { pot() }
        vice.process.mouse(16, 0, 0)
        eventually(60_000) { pot()?.takeIf { it != still } }
    }

    /** POTX as the program last showed it. */
    private fun pot(): Int? = LINE.find(vice.screen())?.groupValues?.get(1)?.toInt()

    private companion object {
        val LINE = Regex("""POT (\d+) \d+ +JOY""")
    }
}
