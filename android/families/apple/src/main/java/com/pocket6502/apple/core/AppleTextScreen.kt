package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.TextGrid

/**
 * The Apple's text screen as AppleWin and KEGS give it (`nativeReadTextScreen`):
 * [flags, columns, 24 × columns screen bytes]. Text mode is all 24 rows; mixed
 * mode the 4 under the picture; graphics alone (or super hi-res) has none. The
 * flags say which [AppleCharacterSet] the bytes are read in. The flags are both
 * engines' APPLE_TEXT_* (cpp/common/apple_text_screen.h), named the same here.
 */
object AppleTextScreen {
    private const val ROWS = 24   // APPLE_TEXT_ROWS
    private const val MIXED_FIRST_ROW = 20
    private const val APPLE_TEXT_MODE = 1
    private const val APPLE_TEXT_MIXED = 2
    private const val APPLE_TEXT_ALTCHARSET = 8
    private const val APPLE_TEXT_MOUSETEXT = 16
    /** Applesoft's `]` and Integer BASIC's `>`. */
    private const val PROMPTS = "]>"

    /** [raw] as text, shown at [area] of the picture; null when there's no text to read. */
    fun decode(raw: IntArray?, area: ScreenArea): TextGrid? {
        if (raw == null || raw.size < 2) return null
        val flags = raw[0]
        val columns = raw[1]
        if (columns <= 0 || raw.size < 2 + ROWS * columns) return null
        val firstRow = when {
            flags and APPLE_TEXT_MODE != 0 -> 0
            flags and APPLE_TEXT_MIXED != 0 -> MIXED_FIRST_ROW
            else -> return null
        }
        val set = when {
            flags and APPLE_TEXT_MOUSETEXT != 0 -> AppleCharacterSet.ALTERNATE_WITH_MOUSETEXT
            flags and APPLE_TEXT_ALTCHARSET != 0 -> AppleCharacterSet.ALTERNATE
            else -> AppleCharacterSet.PRIMARY
        }
        val rows = (firstRow until ROWS).map { row ->
            buildString {
                for (x in 0 until columns) append(set.char(raw[2 + row * columns + x]))
            }
        }
        return TextGrid(columns, ROWS, firstRow, rows, area, PROMPTS)
    }
}

/**
 * The character set the screen's bytes are shown in: the IIe's ALTCHARSET
 * switch (the 80-column firmware turns it on; a II and II Plus have only the
 * primary set). Normal text ($80–$FF) is ASCII with the high bit set in all of them.
 */
enum class AppleCharacterSet {
    /** Inverse $00–$3F; flashing $40–$7F, the same letters. */
    PRIMARY,
    /** The original IIe's: inverse capitals $00–$3F and again $40–$5F, inverse lower case $60–$7F. */
    ALTERNATE,
    /** The enhanced IIe's and IIgs's: as [ALTERNATE], but MouseText at $40–$5F, which isn't text. */
    ALTERNATE_WITH_MOUSETEXT;

    /** One screen byte as a character; a blank for anything that isn't a letter, digit or sign. */
    fun char(byte: Int): Char {
        val b = byte and 0xFF
        val code = when {
            b >= 0x80 -> b and 0x7F
            b >= 0x60 && this != PRIMARY -> b
            b >= 0x40 && this == ALTERNATE_WITH_MOUSETEXT -> return ' '
            else -> (b and 0x3F).let { if (it < 0x20) it + 0x40 else it }
        }
        return if (code in 0x20..0x7E) code.toChar() else ' '
    }
}
