package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PORT_2
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PROGRAM
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.THE_1351_IN_PORT_1
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a 1351 plugged in during play reads the app's mouse and both its buttons, and the stick goes on in the other port. */
@Category(PcHostTest::class)
class C64MouseTest {
    @get:Rule val c64 = C64OnPc()
    private val readings = C64PortReadings(c64)

    @Test
    fun a1351InPort1ReadsTheMouseAndBothItsButtonsAndTheStickStaysInPort2() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.type(PROGRAM + "RUN\n")
        readings.await("BASIC's loop") { true }

        assertTrue(c64.engine.capabilities.controlPortWiring!!.wire(THE_1351_IN_PORT_1))
        readings.assertTheMouseMovesPotX()
        val mouse = c64.engine.capabilities.mouse!!
        mouse.move(0, 0, MouseButtons.PRIMARY)
        readings.await("the left button as PORT 1's fire") { it.port1Fire == 0 && it.port2Fire == 16 }
        mouse.move(0, 0, MouseButtons.of(1))
        readings.await("the right button as PORT 1's up") { it.port1Up == 0 && it.port1Fire == 16 }
        mouse.move(0, 0, MouseButtons.NONE)
        readings.await("both let go") { it.port1Up == 1 && it.port1Fire == 16 }
        c64.engine.capabilities.digitalJoysticks!!.set(PORT_2, JoystickState.FIRE)
        readings.await("the stick's fire in PORT 2") { it.port1Fire == 16 && it.port2Fire == 0 }
    }
}
