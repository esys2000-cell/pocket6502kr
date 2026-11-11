package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PROGRAM
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.THE_1351_IN_PORT_1
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a C64 started with the 1351 in (SYS's pick kept) reads the app's mouse. */
@Category(PcHostTest::class)
class C64MouseAtStartTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aC64StartedWithThe1351InReadsTheMouse() {
        c64.start(controlPorts = THE_1351_IN_PORT_1)
        c64.awaitScreen("READY.")
        c64.type(PROGRAM + "RUN\n")
        C64PortReadings(c64).assertTheMouseMovesPotX()
    }
}
