package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.PasteEncoder
import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.core.PasteSwitch

/**
 * Pasted text as the Atari types it, in ATASCII ([AtariKeyTable.TYPING]),
 * with the OS's caps lock [capitals] on or off: on, every letter types as
 * a capital (Atari BASIC wants capitals); off, a letter types as written.
 * Any other character the Atari's keys type is its code; others aren't
 * typed.
 */
internal class AtariPaste(private val capitals: Boolean) : PasteEncoder {
    /** A logical line of the OS's screen editor: three rows of 38, between its default margins. */
    override val maxLineLength: Int get() = MAX_LINE_LENGTH
    override val newline: Byte = AtariKeyTable.EOL.toByte()
    override val switch: PasteSwitch? get() = null

    override fun read(text: String, at: Int, switchOn: Boolean): PasteRead {
        // A small letter's code is its key, which types the capital while the caps are on.
        val c = text.codePointAt(at)
        if (c !in TYPABLE) return PasteRead.Untypable(c)
        val shown = if (capitals) c.toChar().uppercaseChar() else c.toChar()
        return PasteRead.Keys(listOf(c.toByte()), Character.charCount(c), shown.toString())
    }

    companion object {
        const val MAX_LINE_LENGTH = 3 * 38

        /** The ATASCII codes the Atari's keys type, less the end of line (the paste's own). */
        private val TYPABLE: Set<Int> =
            (0 until 256).filterTo(HashSet()) { it != AtariKeyTable.EOL && AtariKeyTable.TYPING.strokes[it].key != 0 }
    }
}
