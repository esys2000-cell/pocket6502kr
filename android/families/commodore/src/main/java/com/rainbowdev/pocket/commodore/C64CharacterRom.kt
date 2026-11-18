package com.rainbowdev.pocket.commodore

/**
 * The C64's character ROM: the two sets' glyphs ([C64CharacterSet]), 8 rows
 * of 8 pixels each, the high bit leftmost.
 */
internal class C64CharacterRom private constructor(private val bytes: ByteArray) {

    /** Screen code [code]'s glyph in [set]: its 8 rows, top first, each a byte. */
    fun glyph(set: C64CharacterSet, code: Int): ByteArray {
        require(code in 0 until CHARACTERS) { "a screen code is 0 to ${CHARACTERS - 1}, not $code" }
        val start = set.romOffset + code * ROWS
        return bytes.copyOfRange(start, start + ROWS)
    }

    companion object {
        const val ROWS = 8
        private const val CHARACTERS = 256
        private const val SIZE = 2 * CHARACTERS * ROWS

        /** [rom], a C64 character ROM's 4 KB. */
        fun read(rom: ByteArray): C64CharacterRom {
            require(rom.size == SIZE) { "a C64 character ROM is $SIZE bytes, not ${rom.size}" }
            return C64CharacterRom(rom.copyOf())
        }
    }
}
