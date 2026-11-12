package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.TextGrid

/**
 * The Apple's text screen as AppleWin and KEGS give it (`nativeReadTextScreen`):
 * [flags, columns, 24 × columns screen bytes]. Text mode is all 24 rows; mixed
 * mode the 4 under the picture; graphics alone (or super hi-res) has none.
 */
object AppleTextScreen {
    private const val ROWS = 24
    private const val MIXED_FIRST_ROW = 20
    private const val TEXT_MODE = 1
    private const val MIXED = 2
    /** Applesoft's `]` and Integer BASIC's `>`. */
    private const val PROMPTS = "]>"

    /** [raw] as text, shown at [area] of the picture; null when there's no text to read. */
    fun decode(raw: IntArray?, area: ScreenArea): TextGrid? {
        if (raw == null || raw.size < 2) return null
        val flags = raw[0]
        val columns = raw[1]
        if (columns <= 0 || raw.size < 2 + ROWS * columns) return null
        val firstRow = when {
            flags and TEXT_MODE != 0 -> 0
            flags and MIXED != 0 -> MIXED_FIRST_ROW
            else -> return null
        }
        val rows = (firstRow until ROWS).map { row ->
            buildString {
                for (x in 0 until columns) append(char(raw[2 + row * columns + x]))
            }
        }
        return TextGrid(columns, ROWS, firstRow, rows, area, PROMPTS)
    }

    /**
     * One screen byte as a character. Normal ($80–$FF) is ASCII with the high bit
     * set; inverse ($00–$3F) and flashing ($40–$7F) are the same letters, shown
     * differently. MouseText on an enhanced IIe reads as letters too; harmless here.
     */
    fun char(byte: Int): Char {
        val b = byte and 0xFF
        val code = when {
            b >= 0x80 -> b and 0x7F
            else -> (b and 0x3F).let { if (it < 0x20) it + 0x40 else it }
        }
        return if (code in 0x20..0x7E) code.toChar() else ' '
    }
}
