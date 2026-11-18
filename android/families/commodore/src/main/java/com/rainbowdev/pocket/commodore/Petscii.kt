package com.rainbowdev.pocket.commodore

/**
 * PETSCII, the codes the C64's keyboard types and its screen editor prints:
 * what each prints as ([screenCode], the KERNAL's own rule) and what does
 * something instead ([isControl]: colours, cursor moves, RVS, CLR...).
 */
internal object Petscii {
    const val RETURN = 0x0D
    const val REVERSE_ON = 0x12
    const val REVERSE_OFF = 0x92

    /** A code that does something rather than print: $00–$1F and $80–$9F. */
    fun isControl(code: Int): Boolean = code and 0x7F < 0x20

    /**
     * The screen code [code] prints as, unreversed; null for a control code.
     * The screen editor's rule: $40–$5F and $C0–$DF are the letters and the
     * upper graphics, $60–$7F and $A0–$BF their copies, π ($FF) is $5E.
     */
    fun screenCode(code: Int): Int? {
        require(code in 0..0xFF) { "a PETSCII code is a byte, not $code" }
        return when {
            isControl(code) -> null
            code == 0xFF -> 0x5E
            code < 0x40 -> code
            code < 0x60 -> code - 0x40
            code < 0x80 -> code - 0x20
            code < 0xC0 -> code - 0x40
            else -> code - 0x80
        }
    }
}
