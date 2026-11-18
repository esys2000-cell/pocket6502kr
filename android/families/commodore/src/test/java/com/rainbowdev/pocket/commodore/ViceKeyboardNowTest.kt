package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.input.PasteText
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC with [C64RomKeyboard]: the keyboard a start shows
 * follows the character set the C64 shows, read from the core's memory as
 * the engine reads it, and a paste types in that set.
 */
@Category(PcHostTest::class)
class ViceKeyboardNowTest {
    @get:Rule val vice = ViceOnPc()

    private val keyboard = TestRoms.keyboard
    private val memory get() = CoreMemory(vice.process::readMemory)

    @Test
    fun theKeyboardFollowsTheCharacterSetAndPastesInIt() {
        vice.start(vice.write("ready.prg", TestPrograms.program("KEYBOARD", Ending.Ready)))
        vice.awaitScreen("READY.")
        assertEquals("BASIC starts in upper case", LetterCase.CAPITALS, now().unshiftedLetters)

        paste("{swlc}")
        eventually(10_000) { now().takeIf { it.unshiftedLetters == LetterCase.SMALL } }

        // In lower case H is SHIFT H ($C8) and i is I ($49): screen codes $48 and $09.
        paste("{clr}Hi")
        eventually(10_000) { Unit.takeIf { vice.peek(SCREEN) == 0x48 && vice.peek(SCREEN + 1) == 0x09 } }

        // The C64 types no {swuc}: SHIFT and C= together switch back.
        vice.holding(C64Keyboard.encode("LSHIFT", Modifiers.NONE)!!) {
            vice.press(C64Keyboard.encode("CBM", Modifiers.NONE)!!)
        }
        eventually(10_000) { now().takeIf { it.unshiftedLetters == LetterCase.CAPITALS } }
    }

    private fun now(): KeyboardNow = checkNotNull(keyboard.now(memory)) { "BASIC's text screen is up" }

    /** [text] pasted as the keyboard now reads it, typed to the end. */
    private fun paste(text: String) {
        vice.process.type(PasteText.prepare(text, switchOn = false, now().paste).keys)
        eventually(60_000) { vice.process.typingRemaining().takeIf { it == -1 } }
    }

    private companion object {
        const val SCREEN = 0x0400
    }
}
