package com.rainbowdev.pocket.commodore

/**
 * The C64's two character sets, as its character ROM holds them: 256
 * characters of 8 bytes each, the second 128 the first reversed. At power
 * on the C64 shows upper case and graphics; C= + SHIFT (or `CHR$(14)`)
 * switches to lower and upper case, where the shifted letters are the
 * capitals and fewer graphics are left.
 */
internal enum class C64CharacterSet(
    /** Where it starts in the character ROM. */
    val romOffset: Int,
    /** Where the VIC-II sees it in its banks 0 and 2, when it reads the ROM ([C64Video]). */
    val vicAddress: Int
) {
    UPPER_GRAPHICS(0x000, 0x1000),
    LOWER_UPPER(0x800, 0x1800);

    companion object {
        /** The one the C64 shows as it switches on. */
        val AT_POWER_ON = UPPER_GRAPHICS
    }

    /**
     * The screen code [code]'s character in this set, reversed or not (bit
     * 7): `@`, the letters, `[ £ ] ↑ ←`, then space to `?` as ASCII has them,
     * and in lower and upper case the capitals; null for a graphic. With
     * [extendedColour] the top two bits pick the background, and the
     * character is the low six's.
     */
    fun character(code: Int, extendedColour: Boolean = false): Char? {
        val c = code and if (extendedColour) 0x3F else 0x7F
        return when {
            c == 0 -> '@'
            c <= 26 -> (if (this == LOWER_UPPER) 'a' else 'A') + c - 1
            c < 32 -> "[£]↑←"[c - 27]
            c < 64 -> c.toChar()
            this == LOWER_UPPER && c in 65..90 -> 'A' + c - 65
            else -> null
        }
    }
}
