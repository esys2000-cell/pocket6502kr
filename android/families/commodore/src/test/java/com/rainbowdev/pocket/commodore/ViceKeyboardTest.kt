package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC with [C64Keyboard]: pasted text types every
 * character it can, and a key that is SHIFT and another types as the
 * C64's SHIFT and that key do.
 */
@Category(PcHostTest::class)
class ViceKeyboardTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun pastedTextAndShiftedKeysTypeWhatTheyShow() {
        vice.start(vice.write("ready.prg", TestPrograms.program("KEYBOARD", Ending.Ready)))
        vice.awaitScreen("READY.")

        type("PRINT \"$LETTERS_AND_DIGITS\"\n")
        awaitLine(LETTERS_AND_DIGITS)
        type("PRINT \"$PUNCTUATION\"\n")
        awaitLine(PUNCTUATION)

        type("PRINT \"")
        vice.press(C64Keyboard.encode("!", Modifiers.NONE)!!)
        val shift = C64Keyboard.encode("LSHIFT", Modifiers.NONE)!!
        vice.process.key(shift, true)
        vice.press(C64Keyboard.encode("1", Modifiers.NONE)!!)
        vice.process.key(shift, false)
        type("\"\n")
        awaitLine("!!")
    }

    private fun type(text: String) {
        val bytes = text.map { if (it == '\n') C64Keyboard.paste.newline else C64Keyboard.paste.key(it)!! }
        vice.process.type(bytes.toByteArray())
        eventually(60_000) { vice.process.typingRemaining().takeIf { it == -1 } }
    }

    /** Waits until a row of the screen is [text] and nothing else. */
    private fun awaitLine(text: String) {
        try {
            eventually(60_000) { vice.screen().lines().firstOrNull { it.trimEnd() == text } }
        } catch (late: IllegalStateException) {
            throw AssertionError("no line \"$text\" on screen:\n${vice.screen()}", late)
        }
    }

    private companion object {
        const val LETTERS_AND_DIGITS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        const val PUNCTUATION = "!#$%&'()*+,-./:;<=>?@[\\]^_"
    }
}
