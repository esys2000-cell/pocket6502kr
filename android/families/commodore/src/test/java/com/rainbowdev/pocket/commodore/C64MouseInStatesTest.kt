package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.PROGRAM
import com.rainbowdev.pocket.commodore.C64PortReadings.Companion.THE_1351_IN_PORT_1
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * [C64Machine] on the PC: a save state loaded with the 1351 plugged in, as
 * a save with one in loads, keeps its program and reads the app's mouse.
 */
@Category(PcHostTest::class)
class C64MouseInStatesTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aStateLoadedWithThe1351PluggedInKeepsItsProgramAndReadsTheMouse() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.type(PROGRAM)
        val state = File(c64.folder, "state").path
        assertEquals(SaveStateResult.Done, c64.engine.saveState(state))
        c64.type("NEW\n")

        assertEquals(SaveStateResult.Done, c64.engine.loadState(state))
        assertTrue(c64.engine.capabilities.controlPortWiring!!.wire(THE_1351_IN_PORT_1))
        c64.awaitC64Time(1.0)
        c64.type("RUN\n")
        C64PortReadings(c64).assertTheMouseMovesPotX()
    }
}
