package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.PasteEncoder
import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.core.PasteSwitch

/**
 * Pasted text as the C64 types it in one character [set], with the keys
 * its KERNAL has ([typable]: what [KernalKeyTables] types).
 *
 * - A code in braces, as C64 listings write them ([PetcatCodes]):
 *   `{clr}`, `{CBM-A}`, `{147}`, `{$93}`, repeated as `{3 down}` or
 *   `{down*3}`. One the C64 hasn't got is left out and named.
 * - A letter: as the set has it. In upper case and graphics both cases
 *   type the letter; in lower and upper case a capital types with SHIFT.
 *   CAPITALS ARE SHIFTED reads the text as petcat writes it: capitals are
 *   the SHIFTed letters (graphics, or capitals in lower and upper case),
 *   small letters the unshifted.
 * - Any other character: its code in the set's Unicode map
 *   ([UnicodePetscii]): `£`, `π`, `♥`, `▒`, `━`; and `\`, `^` and `_`,
 *   which petcat writes £, ↑ and ← as.
 */
internal class C64Paste(
    private val set: C64CharacterSet,
    private val typable: Set<Int>
) : PasteEncoder {
    override val maxLineLength: Int get() = MAX_LINE_LENGTH
    override val newline: Byte = Petscii.RETURN.toByte()
    /** Only in upper case and graphics: in lower and upper case the text as written already shifts the capitals. */
    override val switch = PasteSwitch("CAPITALS ARE SHIFTED", startsOn = false).takeIf { set == C64CharacterSet.UPPER_GRAPHICS }

    override fun read(text: String, at: Int, switchOn: Boolean): PasteRead =
        braced(text, at) ?: character(text, at, capitalsShifted = switchOn || set == C64CharacterSet.LOWER_UPPER)

    /** A code in braces at [at], shown as written; null when there's none (the brace is then a character). */
    private fun braced(text: String, at: Int): PasteRead? {
        if (text[at] != '{') return null
        val end = (at + 1 until text.length).firstOrNull { text[it] in "}\r\n" }?.takeIf { text[it] == '}' } ?: return null
        val written = text.substring(at, end + 1)
        val code = BracedCode.parse(text.substring(at + 1, end))?.takeIf { it.code in typable } ?: return PasteRead.Unknown(written)
        return PasteRead.Keys(List(code.times) { code.code.toByte() }, written.length, written)
    }

    /** A character at [at], shown as the set draws it. */
    private fun character(text: String, at: Int, capitalsShifted: Boolean): PasteRead {
        val c = text.codePointAt(at)
        val codes = (letter(c, capitalsShifted) ?: PETCAT_ASCII[c])?.let(::listOf) ?: UnicodePetscii.codes(set, c)
        val typed = codes.firstOrNull { it in typable } ?: return PasteRead.Untypable(c)
        val shown = String(Character.toChars(checkNotNull(UnicodePetscii.character(set, typed))))
        return PasteRead.Keys(listOf(typed.toByte()), Character.charCount(c), shown)
    }

    /** An ASCII letter's code, with SHIFT for a capital when [capitalsShifted]; null when [c] isn't one. */
    private fun letter(c: Int, capitalsShifted: Boolean): Int? {
        val capital = c in 'A'.code..'Z'.code
        if (!capital && c !in 'a'.code..'z'.code) return null
        val unshifted = c.toChar().uppercaseChar().code
        return if (capital && capitalsShifted) unshifted + SHIFTED_LETTERS else unshifted
    }

    /** A code in braces, as petcat reads one, without them. */
    private data class BracedCode(val code: Int, val times: Int) {
        companion object {
            /** At most this many of one code: a listing's repeats are a screen line or two. */
            private const val MOST_TIMES = 255
            private val COUNT_FIRST = Regex("""(\d+) ?(.+)""")
            private val COUNT_AFTER = Regex("""(.+)\*(\d+)""")
            private val DECIMAL = Regex("""\d{1,3}""")
            private val HEX = Regex("""\$([0-9a-fA-F]{2})""")

            fun parse(inside: String): BracedCode? {
                DECIMAL.matchEntire(inside)?.let { return inside.toInt().takeIf { it <= 0xFF }?.let { BracedCode(it, 1) } }
                COUNT_FIRST.matchEntire(inside)?.let { m -> return name(m.groupValues[2])?.times(m.groupValues[1]) }
                COUNT_AFTER.matchEntire(inside)?.let { m -> return name(m.groupValues[1])?.times(m.groupValues[2]) }
                return name(inside)
            }

            private fun name(name: String): BracedCode? =
                (HEX.matchEntire(name)?.let { it.groupValues[1].toInt(16) } ?: PetcatCodes.code(name))?.let { BracedCode(it, 1) }

            private fun BracedCode.times(count: String): BracedCode? =
                count.toIntOrNull()?.takeIf { it in 1..MOST_TIMES }?.let { copy(times = it) }
        }
    }

    companion object {
        /** BASIC stops taking a line at 80 characters: two screen lines. */
        const val MAX_LINE_LENGTH = 80
        /** A letter's code with SHIFT: $41 'A' to $C1. */
        private const val SHIFTED_LETTERS = 0x80
        /** The ASCII petcat writes the C64's £, ↑ and ← as (`_p_toascii`). */
        private val PETCAT_ASCII = mapOf('\\'.code to 0x5C, '^'.code to 0x5E, '_'.code to 0x5F)
    }
}
