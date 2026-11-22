package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A key on the core's keyboard reaches the machine as POKEY's key code,
 * read from the OS's copy CH: the key's code with SHIFT's and CTRL's bits,
 * as the Atari's own keyboard gives it (tools/patches/atari800-libretro/
 * 0005). So SHIFT and < is CLEAR, CTRL and - is the cursor up, SHIFT and
 * BACK S deletes the line; and either Shift or Ctrl key is SHIFT or CTRL.
 */
@Category(PcHostTest::class)
class AtariKeyboardTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun eachKeyReachesTheMachineWithItsShiftAndCtrlBits() {
        atari.start(atari.write("watch.xex", AtariPrograms.watcher("WATCHING")))
        atari.awaitScreen("WATCHING")
        for (press in PRESSES) {
            press.modifier?.let { atari.process.key(it, down = true) }
            atari.process.key(press.key, down = true)
            Thread.sleep(HOLD_MS)
            atari.process.key(press.key, down = false)
            press.modifier?.let { atari.process.key(it, down = false) }
            try {
                eventually(5_000) { atari.peek(CH).takeIf { it == press.code } }
            } catch (late: IllegalStateException) {
                throw AssertionError("${press.what}: CH never read %x, still %x".format(press.code, atari.peek(CH)), late)
            }
        }
    }

    /** [key] with [modifier] held: the Atari's [code], which is [what]. */
    private class Press(val what: String, val modifier: Int?, val key: Int, val code: Int)

    private companion object {
        // libretro.h's RETROK codes.
        const val BACKSPACE = 8
        const val ASTERISK = 42
        const val PLUS = 43
        const val MINUS = 45
        const val LESS = 60
        const val EQUALS = 61
        const val GREATER = 62
        const val A = 97
        const val RSHIFT = 303
        const val LSHIFT = 304
        const val RCTRL = 305
        const val LCTRL = 306

        /** POKEY's codes for the keys, and its SHIFT and CTRL bits (akey.h). */
        const val SHIFT = 0x40
        const val CTRL = 0x80

        // A different code after each, so each shows in CH.
        val PRESSES = listOf(
            Press("A", null, A, 0x3F),
            Press("SHIFT A (right)", RSHIFT, A, 0x3F or SHIFT),
            Press("CTRL A (right)", RCTRL, A, 0x3F or CTRL),
            Press("SHIFT A (left)", LSHIFT, A, 0x3F or SHIFT),
            Press("CTRL A (left)", LCTRL, A, 0x3F or CTRL),
            Press("<", null, LESS, 0x36),
            Press("CLEAR", LSHIFT, LESS, 0x36 or SHIFT),
            Press(">", null, GREATER, 0x37),
            Press("INSERT LINE", LSHIFT, GREATER, 0x37 or SHIFT),
            Press("INSERT CHAR", LCTRL, GREATER, 0x37 or CTRL),
            Press("BACK S", null, BACKSPACE, 0x34),
            Press("DELETE LINE", LSHIFT, BACKSPACE, 0x34 or SHIFT),
            Press("DELETE CHAR", LCTRL, BACKSPACE, 0x34 or CTRL),
            Press("-", null, MINUS, 0x0E),
            Press("_", LSHIFT, MINUS, 0x0E or SHIFT),
            Press("cursor up", LCTRL, MINUS, 0x0E or CTRL),
            Press("=", null, EQUALS, 0x0F),
            Press("|", LSHIFT, EQUALS, 0x0F or SHIFT),
            Press("cursor down", LCTRL, EQUALS, 0x0F or CTRL),
            Press("+", null, PLUS, 0x06),
            Press("\\", LSHIFT, PLUS, 0x06 or SHIFT),
            Press("cursor left", LCTRL, PLUS, 0x06 or CTRL),
            Press("*", null, ASTERISK, 0x07),
            Press("^", LSHIFT, ASTERISK, 0x07 or SHIFT),
            Press("cursor right", LCTRL, ASTERISK, 0x07 or CTRL)
        )

        /** The OS's copy of the last key's code. */
        const val CH = 0x2FC
        /** Long enough for a frame or two to see the key down. */
        const val HOLD_MS = 200L
    }
}
