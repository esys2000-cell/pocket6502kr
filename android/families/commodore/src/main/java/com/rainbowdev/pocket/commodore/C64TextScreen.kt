package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.TextGrid
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.libretro.CoreTextScreen

/**
 * The C64's text screen, where the VIC-II reads it: 40 × 25 screen codes in
 * the 1 KB $D018 points to, in the 16 KB bank CIA 2's port A picks
 * (tools/patches/vice-libretro lists both chips' registers as "IO"). Only
 * text drawn with the character ROM is read, as only it says which letter a
 * code is: a bitmap screen, a blanked one, or a game's own font has none.
 */
object C64TextScreen : CoreTextScreen {
    private const val COLUMNS = 40
    private const val ROWS = 25
    private const val IO = "IO"
    private const val RAM = ""

    private const val VIC_CONTROL = 0xD011L
    private const val CIA2_PORT_A = 0xDD00L
    private const val BANK_SIZE = 0x4000
    private const val SCREEN_SIZE = 0x400
    private const val CHARACTERS_SIZE = 0x800
    /** Where the character ROM shows in the VIC-II's banks 0 and 2: upper case and graphics, then lower and upper case. */
    private const val UPPER_CASE_ROM = 0x1000
    private const val LOWER_CASE_ROM = 0x1800

    override fun read(memory: CoreMemory, area: ScreenArea): TextGrid? {
        // $D011 to $D018: control 1, ..., control 2 at +5, memory pointers at +7.
        val vic = memory.read(IO, VIC_CONTROL, 8) ?: return null
        val cia2 = memory.read(IO, CIA2_PORT_A, 3) ?: return null
        val control = vic[0].toInt()
        val bitmap = control and 0x20 != 0
        val extendedColour = control and 0x40 != 0
        val multicolour = vic[5].toInt() and 0x10 != 0
        val displayOn = control and 0x10 != 0
        if (bitmap || !displayOn || (extendedColour && multicolour)) return null

        val pointers = vic[7].toInt() and 0xFF
        // The port's lines read high where they're inputs (DDRA, at +2), and pick bank 3 − their value.
        val bank = 3 - ((cia2[0].toInt() or cia2[2].toInt().inv()) and 3)
        val characters = ((pointers shr 1) and 7) * CHARACTERS_SIZE
        val lowerCase = when {
            bank % 2 == 1 -> return null
            characters == UPPER_CASE_ROM -> false
            characters == LOWER_CASE_ROM -> true
            else -> return null
        }
        val screen = bank * BANK_SIZE + (pointers shr 4) * SCREEN_SIZE
        val codes = memory.read(RAM, screen.toLong(), COLUMNS * ROWS) ?: return null
        val rows = (0 until ROWS).map { row ->
            buildString {
                for (column in 0 until COLUMNS) append(char(codes[row * COLUMNS + column].toInt(), lowerCase, extendedColour))
            }
        }
        return TextGrid(COLUMNS, ROWS, firstRow = 0, rows, area)
    }

    /**
     * One screen code as a character, reversed or not (bit 7): `@`, the
     * letters, `[ £ ] ↑ ←`, then space to `?` as ASCII has them. Above, the
     * upper-case set has graphics, the lower-case set the capitals and
     * graphics; a graphic is a space. With extended colour, the top two bits
     * pick the background, and the character is the low six's.
     */
    fun char(code: Int, lowerCase: Boolean, extendedColour: Boolean = false): Char {
        val c = code and if (extendedColour) 0x3F else 0x7F
        return when {
            c == 0 -> '@'
            c <= 26 -> (if (lowerCase) 'a' else 'A') + c - 1
            c < 32 -> "[£]↑←"[c - 27]
            c < 64 -> c.toChar()
            lowerCase && c in 65..90 -> 'A' + c - 65
            else -> ' '
        }
    }
}
