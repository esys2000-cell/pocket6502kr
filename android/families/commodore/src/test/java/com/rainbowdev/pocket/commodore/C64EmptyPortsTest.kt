package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PORT_2
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: with the stick out of PORT 2, both ports read as nothing in them, whatever the app's stick does. */
@Category(PcHostTest::class)
class C64EmptyPortsTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun withTheStickOutBothPortsReadAsEmpty() {
        c64.start(controlPorts = C64Model.PORTS.default.with(PORT_2, PortOccupant.Empty))
        c64.awaitScreen("READY.")
        c64.type("10 PRINT \"PORTS\";PEEK(56320)AND31;PEEK(56321)AND31\n20 GOTO 10\nRUN\n")
        c64.awaitLine("PORTS 31  31")
        val sticks = c64.engine.capabilities.digitalJoysticks!!
        for (port in 0..1) sticks.set(port, JoystickState.FIRE)
        c64.awaitC64Time(0.5)
        val readings = c64.screen().lines().map { it.trimEnd() }.filter(READING::matches)
        assertEquals("fire held reaches neither port", setOf("PORTS 31  31"), readings.toSet())
    }

    private companion object {
        /** A whole line the program printed: the screen can be read while it prints the last. */
        val READING = Regex("""PORTS +\d+ +\d+""")
    }
}
