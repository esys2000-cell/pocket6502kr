package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: the stick on PORT 1 and on PORT 2 reaches the C64's port of that number. */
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
        sticks.set(PORT_1, JoystickState.FIRE)
        c64.awaitLine("PORTS 16  0")
        sticks.set(PORT_1, JoystickState.NONE)
        sticks.set(C64Model.PORTS.default, JoystickState.FIRE)
        c64.awaitLine("PORTS 0  16")
    }

    private companion object {
        const val PORT_1 = 0
    }
}
