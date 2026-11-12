package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.libretro.eventually

/** What a BASIC loop on [c64] reads of its joystick ports: POTX, each port's fire, and PORT 1's left and up. */
class C64PortReadings(private val c64: C64OnPc) {
    data class Reading(val potX: Int, val port1Fire: Int, val port2Fire: Int, val port1Left: Int, val port1Up: Int)

    /** The newest line [PROGRAM] printed, once [wanted]; fails after a minute, showing the screen. */
    fun await(what: String, wanted: (Reading) -> Boolean): Reading = try {
        eventually(60_000) { newest()?.takeIf(wanted) }
    } catch (late: IllegalStateException) {
        throw AssertionError("no reading of $what within a minute:\n${c64.screen()}", late)
    }

    /** The 1351 counts its moves into POTX's bits 1 to 6. */
    fun assertTheMouseMovesPotX() {
        val still = await("the 1351's POTX") { it.potX < 128 }.potX
        c64.engine.capabilities.mouse!!.move(16, 0, MouseButtons.NONE)
        await("POTX moved from $still") { it.potX != still && it.potX < 128 }
    }

    private fun newest(): Reading? = c64.screen().lines().mapNotNull { LINE.matchEntire(it.trimEnd()) }.lastOrNull()
        ?.destructured?.let { (potX, port1, port2, left, up) ->
            Reading(potX.toInt(), port1.toInt(), port2.toInt(), left.toInt(), up.toInt())
        }

    companion object {
        const val PORT_1 = 0
        const val PORT_2 = 1
        /** The C64's ports as it starts, with the 1351 put in PORT 1: the stick stays in PORT 2. */
        val THE_1351_IN_PORT_1 = C64Model.PORTS.default.with(PORT_1, PortOccupant.Device(C64PortDevice.MOUSE_1351))
        /** As [THE_1351_IN_PORT_1], with paddles. */
        val PADDLES_IN_PORT_1 = C64Model.PORTS.default.with(PORT_1, PortOccupant.Device(C64PortDevice.PADDLES))
        /** Paddles in PORT 1, the 1351 in PORT 2, and the stick out. */
        val PADDLES_AND_THE_1351 = PADDLES_IN_PORT_1.with(PORT_2, PortOccupant.Device(C64PortDevice.MOUSE_1351))
        /**
         * SID's POTX reads PORT 1 while the keyboard is scanned; fire pulls bit 4
         * of CIA 1's port B (PORT 1) or A (PORT 2) low, paddle 1's fire bit 2 (left),
         * and the 1351's right button bit 0 (up).
         */
        const val PROGRAM =
            "10 A=PEEK(56321):PRINT\"M\";PEEK(54297);A AND16;PEEK(56320)AND16;A AND4;A AND1\n20 GOTO 10\n"
        private val LINE = Regex("""M (\d+) +(\d+) +(\d+) +(\d+) +(\d+)""")
    }
}
