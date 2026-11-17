package com.pocket6502

/** Reads a C source file's code, without its comments, for [NoMachineNamesTest]. */
object CCode {

    /**
     * [source] with its comments blanked out, lines kept where they were.
     * Strings and characters are code: a comment's opening mark inside one
     * doesn't start a comment. C's block comments don't nest.
     */
    fun codeOf(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        fun keep(n: Int) { out.append(source, i, i + n); i += n }
        fun blankTo(end: Int) {
            while (i < end) out.append(if (source[i++] == '\n') '\n' else ' ')
        }
        while (i < source.length) {
            when {
                source.startsWith("//", i) -> blankTo(source.indexOf('\n', i).takeIf { it >= 0 } ?: source.length)
                source.startsWith("/*", i) -> blankTo(source.indexOf("*/", i + 2).takeIf { it >= 0 }?.plus(2) ?: source.length)
                source[i] == '"' || source[i] == '\'' -> keep(quotedLength(source, i))
                else -> keep(1)
            }
        }
        return out.toString()
    }

    /** The length of the string or character at [start], its quotes and escapes included. */
    private fun quotedLength(source: String, start: Int): Int {
        val quote = source[start]
        var i = start + 1
        while (i < source.length && source[i] != quote && source[i] != '\n') i += if (source[i] == '\\') 2 else 1
        return minOf(i + 1, source.length) - start
    }
}
