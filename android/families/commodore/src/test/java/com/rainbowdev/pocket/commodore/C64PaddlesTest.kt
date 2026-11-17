package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PADDLES_IN_PORT_1
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PORT_2
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PROGRAM
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: paddles plugged in during play turn to the dial and fire with it, and the stick in the other port still fires. */
@Category(PcHostTest::class)
class C64PaddlesTest {
    @get:Rule val c64 = C64OnPc()
    private val readings = C64PortReadings(c64)

    @Test
    fun paddlesInPort1FollowTheDialAndTheStickInPort2StillFires() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.type(PROGRAM + "RUN\n")
        readings.await("BASIC's loop") { true }

        assertTrue(c64.engine.capabilities.controlPortWiring!!.wire(PADDLES_IN_PORT_1))
        assertEquals("they take no mouse", 0, c64.engine.capabilities.mouse!!.buttons)
        val dial = c64.engine.capabilities.dial!!
        dial.set(100 / 255f, firing = false)
        readings.await("paddle 1 turned to 100") { it.potX == 100 && it.port1Left == 4 }
        dial.set(100 / 255f, firing = true)
        readings.await("paddle 1's fire") { it.potX == 100 && it.port1Left == 0 }
        dial.set(1f, firing = false)
        readings.await("paddle 1 turned all the way") { it.potX == 255 && it.port1Left == 4 }

        c64.engine.capabilities.digitalJoysticks!!.set(PORT_2, JoystickState.FIRE)
        readings.await("PORT 2's fire beside paddles") { it.port2Fire == 0 }
    }
}
