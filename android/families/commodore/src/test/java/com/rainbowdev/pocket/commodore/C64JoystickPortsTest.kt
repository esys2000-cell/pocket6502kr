package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PORT_1
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PORT_2
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: the stick in PORT 2 and in PORT 1 reaches the C64's port of that number. */
@Category(PcHostTest::class)
class C64JoystickPortsTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun eachPortsFireReachesItsOwnPort() {
        c64.start()
        c64.awaitScreen("READY.")
        // CIA 1's port A is the C64's PORT 2, port B its PORT 1; fire pulls bit 4 low.
        c64.type("10 PRINT \"PORTS\";PEEK(56320)AND16;PEEK(56321)AND16\n20 GOTO 10\nRUN\n")
        c64.awaitLine("PORTS 16  16")

        val sticks = c64.engine.capabilities.digitalJoysticks!!
        sticks.set(PORT_2, JoystickState.FIRE)
        c64.awaitLine("PORTS 0  16")
        sticks.set(PORT_2, JoystickState.NONE)
        assertTrue(c64.engine.capabilities.controlPortWiring!!.wire(C64Model.PORTS.default.with(PORT_1, PortOccupant.Joystick(0))))
        sticks.set(PORT_1, JoystickState.FIRE)
        c64.awaitLine("PORTS 16  0")
    }
}
