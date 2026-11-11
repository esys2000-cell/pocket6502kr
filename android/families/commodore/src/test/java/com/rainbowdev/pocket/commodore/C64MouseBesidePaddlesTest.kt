package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PADDLES_AND_THE_1351
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PROGRAM
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: the 1351 and paddles in together, each driven by its own input alone. */
@Category(PcHostTest::class)
class C64MouseBesidePaddlesTest {
    @get:Rule val c64 = C64OnPc()
    private val readings = C64PortReadings(c64)

    @Test
    fun the1351InPort2AndPaddlesInPort1KeepToTheirOwnInputs() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.type(PROGRAM + "RUN\n")
        readings.await("BASIC's loop") { true }

        assertTrue(c64.engine.capabilities.controlPortWiring!!.wire(PADDLES_AND_THE_1351))
        assertEquals("the 1351's", 2, c64.engine.capabilities.mouse!!.buttons)
        val dial = c64.engine.capabilities.dial!!
        dial.set(100 / 255f, firing = false)
        readings.await("paddle 1 turned to 100") { it.potX == 100 }

        c64.engine.capabilities.mouse!!.move(16, 0, MouseButtons.PRIMARY)
        readings.await("the 1351's button in PORT 2 alone, the paddle unmoved") {
            it.port2Fire == 0 && it.port1Left == 4 && it.potX == 100
        }
        c64.engine.capabilities.mouse!!.move(0, 0, MouseButtons.NONE)
        dial.set(100 / 255f, firing = true)
        readings.await("paddle 1's fire alone") { it.port1Left == 0 && it.port2Fire == 16 }
    }
}
