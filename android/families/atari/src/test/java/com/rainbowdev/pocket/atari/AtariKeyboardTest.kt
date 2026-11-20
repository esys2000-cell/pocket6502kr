package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A key on the core's keyboard reaches the machine as POKEY's key code,
 * read from the OS's copy CH. SHIFT is the right Shift key only: the core
 * reads RETROK_RSHIFT (core-mapper.c), not the left one.
 */
@Category(PcHostTest::class)
class AtariKeyboardTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aLetterAndAShiftedLetterReachTheMachine() {
        atari.start(atari.write("watch.xex", AtariPrograms.watcher("WATCHING")))
        atari.awaitScreen("WATCHING")
        tap(LETTER_A)
        await(KEY_A)
        atari.process.key(RIGHT_SHIFT, down = true)
        tap(LETTER_A)
        atari.process.key(RIGHT_SHIFT, down = false)
        await(KEY_A or SHIFTED)
    }

    private fun tap(key: Int) {
        atari.process.key(key, down = true)
        Thread.sleep(HOLD_MS)
        atari.process.key(key, down = false)
    }

    private fun await(code: Int) {
        try {
            eventually(5_000) { atari.peek(CH).takeIf { it == code } }
        } catch (late: IllegalStateException) {
            throw AssertionError("CH never read %x, still %x".format(code, atari.peek(CH)), late)
        }
    }

    private companion object {
        const val LETTER_A = 97     // RETROK_a
        const val RIGHT_SHIFT = 303 // RETROK_RSHIFT
        /** The OS's copy of the last key's code. */
        const val CH = 0x2FC
        /** POKEY's code for A, and its SHIFT bit. */
        const val KEY_A = 0x3F
        const val SHIFTED = 0x40
        /** Long enough for a frame or two to see the key down. */
        const val HOLD_MS = 200L
    }
}
