package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * Paddles plugged into port 1 during play, wired as [AtariMachine] wires
 * them (patch 0010): paddle A turns with the port's RetroPad's left stick
 * across, end to end over POKEY's range, and the pad's fire presses its
 * button, which is the joystick's left line, not the trigger. Read as a
 * program would, from the OS's copies of the pots and lines (PADDL0,
 * PTRIG0, STRIG0). A port with no paddles reads its pots' top, as the
 * machine's do with nothing on them.
 */
@Category(PcHostTest::class)
class AtariPaddlesTest {
    @get:Rule val atari = AtariOnPc()
    private val machine = AtariMachine()

    @Test
    fun paddlesInPort1TurnWithItsStickAndPressTheirButtonWithItsFire() {
        atari.start(atari.write("watch.xex", AtariPrograms.watcher("WATCHING")), options = machine.ports(null).options)
        atari.awaitScreen("WATCHING")
        await("a joystick port's pot reads as an empty one's", PADDL0, TOP)

        val paddles = ControlPorts(AtariPorts.XL, listOf(PortOccupant.Device(AtariPortDevice.PADDLES), PortOccupant.Empty))
        val wired = machine.ports(paddles)
        assertTrue("the core takes paddles during play", atari.process.setOptions(wired.options))
        val pad = checkNotNull(wired.dialPad) { "the paddles take the dial" }

        atari.process.analog(pad, LEFT_STICK, STICK_LEFT, STICK_MIDDLE)
        await("paddle A turned to one end", PADDL0, BOTTOM)
        await("paddle B, the stick's other axis, in the middle", PADDL1, MIDDLE)
        atari.process.analog(pad, LEFT_STICK, STICK_RIGHT, STICK_MIDDLE)
        await("paddle A turned to the other end", PADDL0, TOP)
        atari.process.analog(pad, LEFT_STICK, STICK_MIDDLE, STICK_MIDDLE)
        await("paddle A in the middle", PADDL0, MIDDLE)

        atari.process.joypad(pad, 1 shl FIRE)
        await("paddle A's button", PTRIG0, PRESSED)
        assertEquals("paddles have no trigger", RELEASED, atari.peek(STRIG0))
        atari.process.joypad(pad, 0)
        await("paddle A's button let go", PTRIG0, RELEASED)
    }

    private fun await(what: String, address: Int, expected: Int) {
        try {
            eventually(5_000) { atari.peek(address).takeIf { it == expected } }
        } catch (late: IllegalStateException) {
            throw AssertionError("$what: $%x never read %d, still %d".format(address, expected, atari.peek(address)), late)
        }
    }

    private companion object {
        const val LEFT_STICK = 0 // RETRO_DEVICE_INDEX_ANALOG_LEFT
        const val FIRE = 0 // RETRO_DEVICE_ID_JOYPAD_B
        const val STICK_LEFT = -32768
        const val STICK_MIDDLE = 0
        const val STICK_RIGHT = 32767

        /** The OS's copies of pots 0 and 1, port 1's paddles A and B, and of their buttons and the stick's trigger. */
        const val PADDL0 = 0x270
        const val PADDL1 = 0x271
        const val PTRIG0 = 0x27C
        const val STRIG0 = 0x284

        /** POKEY's pot range as atari800 reads it (INPUT_mouse_pot_min and _max), and the stick's middle in it. */
        const val BOTTOM = 1
        const val TOP = 228
        const val MIDDLE = 115
        const val PRESSED = 0
        const val RELEASED = 1
    }
}
