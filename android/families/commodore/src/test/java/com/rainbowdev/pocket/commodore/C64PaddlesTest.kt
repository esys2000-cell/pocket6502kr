package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PADDLES_IN_PORT_1
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PORT_2
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PROGRAM
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: paddles plugged in during play turn with the app's mouse, and the stick is off. */
@Category(PcHostTest::class)
class C64PaddlesTest {
    @get:Rule val c64 = C64OnPc()
    private val readings = C64PortReadings(c64)

    @Test
    fun paddlesInPort1TurnWithTheMouseAndTheStickIsOff() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.type(PROGRAM + "RUN\n")
        readings.await("BASIC's loop") { true }

        assertTrue(c64.engine.capabilities.controlPortWiring!!.wire(PADDLES_IN_PORT_1))
        assertEquals(1, c64.engine.capabilities.mouse!!.buttons)
        val still = readings.await("paddle 1's POTX") { true }.potX
        c64.engine.capabilities.mouse!!.move(40, 0, MouseButtons.NONE)
        readings.await("paddle 1 turned from $still") { it.potX != still }

        c64.engine.capabilities.digitalJoysticks!!.set(PORT_2, JoystickState.FIRE)
        c64.awaitC64Time(0.5)
        assertEquals("the stick's fire is off with paddles in", 16, readings.await("PORT 2's fire") { true }.port2Fire)
    }
}
