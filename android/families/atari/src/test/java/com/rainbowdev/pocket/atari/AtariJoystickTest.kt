package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The first joystick is RetroPad port 0: its directions and B (fire) reach
 * the machine, read as a program would, from the OS's copies STICK0 and
 * STRIG0, which it takes from the hardware every frame.
 */
@Category(PcHostTest::class)
class AtariJoystickTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theFirstJoysticksDirectionsAndFireReachTheMachine() {
        atari.start(atari.write("watch.xex", AtariPrograms.watcher("WATCHING")))
        atari.awaitScreen("WATCHING")
        await(STICK0, CENTRED)
        for ((button, stick) in listOf(UP to 14, DOWN to 13, LEFT to 11, RIGHT to 7)) {
            atari.process.joypad(0, 1 shl button)
            await(STICK0, stick)
        }
        atari.process.joypad(0, 1 shl FIRE)
        await(STICK0, CENTRED)
        await(STRIG0, PRESSED)
        atari.process.joypad(0, 0)
        await(STRIG0, RELEASED)
    }

    private fun await(address: Int, expected: Int) {
        try {
            eventually(5_000) { atari.peek(address).takeIf { it == expected } }
        } catch (late: IllegalStateException) {
            throw AssertionError("$%x never read %d, still %d".format(address, expected, atari.peek(address)), late)
        }
    }

    private companion object {
        // RETRO_DEVICE_ID_JOYPAD_*.
        const val FIRE = 0 // B
        const val UP = 4
        const val DOWN = 5
        const val LEFT = 6
        const val RIGHT = 7
        /** The OS's copies of the first stick and its button. */
        const val STICK0 = 0x278
        const val STRIG0 = 0x284
        /** STICK0's bits, 0 while pushed: up, down, left, right. */
        const val CENTRED = 15
        const val PRESSED = 0
        const val RELEASED = 1
    }
}
