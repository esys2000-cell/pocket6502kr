package com.pocket6502.words

/** The 8 big keys (phone keypad): left ABC DEF GHI JKL, right MNO PQRS TUV WXYZ. */
object Keypad {
    val GROUPS = listOf("ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ")

    /** The big key [c] is on (0–7), or -1 (a digit, punctuation). */
    fun groupOf(c: Char): Int = GROUPS.indexOfFirst { c.uppercaseChar() in it }

    /** "take" → "6031": the big keys that spell [text] (ABC 0 … WXYZ 7); null if a character is on none. */
    fun code(text: String): String? = buildString(text.length) {
        for (c in text) {
            val group = groupOf(c)
            if (group < 0) return null
            append('0' + group)
        }
    }

    /** The big keys behind [keys] (an exact letter counts as its key); null for a digit. */
    fun code(keys: List<WordKey>): String? = buildString(keys.size) {
        for (key in keys) {
            val group = when (key) {
                is WordKey.Group -> key.index
                is WordKey.Exact -> groupOf(key.char)
            }
            if (group < 0) return null
            append('0' + group)
        }
    }
}
