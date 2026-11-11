package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.PluggedIn
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a 1351 plugged in during play reads the app's mouse, and the stick goes on in the other port. */
@Category(PcHostTest::class)
class C64MouseTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun a1351InPort1ReadsTheMouseAndTheStickStaysInPort2() {
        c64.start()
        c64.awaitScreen("READY.")
        // SID's POTX reads PORT 1 while the keyboard is scanned; fire pulls bit 4 of CIA 1's port B (PORT 1) or A (PORT 2) low.
        c64.type("10 PRINT \"M\";PEEK(54297);PEEK(56321)AND16;PEEK(56320)AND16\n20 GOTO 10\nRUN\n")
        awaitReading("BASIC's loop") { true }

        assertTrue(c64.engine.capabilities.portDevices!!.plug(PluggedIn(C64PortDevice.MOUSE_1351.index, PORT_1)))
        val mouse = c64.engine.capabilities.mouse!!
        // The 1351 counts its moves into POTX's bits 1 to 6.
        val still = awaitReading("the 1351's POTX") { it.potX < 128 }.potX
        mouse.move(16, 0, MouseButtons.NONE)
        awaitReading("POTX moved from $still") { it.potX != still && it.potX < 128 }

        mouse.move(0, 0, MouseButtons.PRIMARY)
        awaitReading("the left button as PORT 1's fire") { it.port1Fire == 0 && it.port2Fire == 16 }
        mouse.move(0, 0, MouseButtons.NONE)
        c64.engine.capabilities.digitalJoysticks!!.set(C64Model.PORTS.default, JoystickState.FIRE)
        awaitReading("the stick's fire in PORT 2") { it.port1Fire == 16 && it.port2Fire == 0 }
    }

    private data class Reading(val potX: Int, val port1Fire: Int, val port2Fire: Int)

    /** The newest line BASIC's loop printed, once [wanted]; fails after a minute, showing the screen. */
    private fun awaitReading(what: String, wanted: (Reading) -> Boolean): Reading = try {
        eventually(60_000) { newestReading()?.takeIf(wanted) }
    } catch (late: IllegalStateException) {
        throw AssertionError("no reading of $what within a minute:\n${c64.screen()}", late)
    }

    private fun newestReading(): Reading? = c64.screen().lines().mapNotNull { LINE.matchEntire(it.trimEnd()) }.lastOrNull()
        ?.destructured?.let { (potX, port1, port2) -> Reading(potX.toInt(), port1.toInt(), port2.toInt()) }

    private companion object {
        const val PORT_1 = 0
        val LINE = Regex("""M (\d+) +(\d+) +(\d+)""")
    }
}
