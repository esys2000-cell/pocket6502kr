package com.pocket6502

/** Reads a Kotlin source file's code, without its comments, for [NoMachineNamesTest]. */
object KotlinCode {

    /**
     * [source] with its comments blanked out, lines kept where they were.
     * Strings, string templates and characters are code: a comment's
     * opening mark inside one doesn't start a comment.
     */
    fun codeOf(source: String): String {
        val out = StringBuilder(source.length)
        // What's open at this point: a string, a raw string, or code (a template's, if inside a string).
        val open = ArrayDeque<Open>().apply { addLast(Open.Code(template = false)) }
        var i = 0
        fun keep(n: Int) { out.append(source, i, i + n); i += n }
        fun blankTo(end: Int) {
            while (i < end) out.append(if (source[i++] == '\n') '\n' else ' ')
        }
        while (i < source.length) {
            when (val now = open.last()) {
                is Open.Code -> when {
                    source.startsWith("//", i) -> blankTo(source.indexOf('\n', i).takeIf { it >= 0 } ?: source.length)
                    source.startsWith("/*", i) -> blankTo(blockCommentEnd(source, i))
                    source.startsWith("\"\"\"", i) -> { keep(3); open.addLast(Open.Raw) }
                    source[i] == '"' -> { keep(1); open.addLast(Open.Str) }
                    source[i] == '\'' -> keep(charLiteralLength(source, i))
                    source[i] == '{' -> { now.braces++; keep(1) }
                    source[i] == '}' && now.braces == 0 && now.template -> { open.removeLast(); keep(1) }
                    source[i] == '}' -> { now.braces--; keep(1) }
                    else -> keep(1)
                }
                Open.Str -> when {
                    source[i] == '\\' -> keep(minOf(2, source.length - i))
                    source.startsWith("\${", i) -> { keep(2); open.addLast(Open.Code(template = true)) }
                    source[i] == '"' -> { keep(1); open.removeLast() }
                    else -> keep(1)
                }
                Open.Raw -> when {
                    source.startsWith("\${", i) -> { keep(2); open.addLast(Open.Code(template = true)) }
                    source.startsWith("\"\"\"", i) -> { keep(3); open.removeLast() }
                    else -> keep(1)
                }
            }
        }
        return out.toString()
    }

    /** Where the block comment at [start] ends (Kotlin's nest). */
    private fun blockCommentEnd(source: String, start: Int): Int {
        var depth = 0
        var i = start
        while (i < source.length) {
            when {
                source.startsWith("/*", i) -> { depth++; i += 2 }
                source.startsWith("*/", i) -> { depth--; i += 2; if (depth == 0) return i }
                else -> i++
            }
        }
        return source.length
    }

    /** The length of the character literal at [start]: `'a'`, `'\''`, `'\u0041'`. */
    private fun charLiteralLength(source: String, start: Int): Int {
        var i = start + 1
        i += if (i < source.length && source[i] == '\\') 2 else 1
        while (i < source.length && source[i] != '\'') i++
        return minOf(i + 1, source.length) - start
    }

    private sealed interface Open {
        class Code(val template: Boolean) : Open { var braces = 0 }
        object Str : Open
        object Raw : Open
    }
}
