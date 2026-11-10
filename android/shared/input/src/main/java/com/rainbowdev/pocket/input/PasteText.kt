package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.PasteEncoder
import java.io.ByteArrayOutputStream

/**
 * Clipboard text turned into the machine's keystrokes ([PasteEncoder]), plus
 * what the preview dialog needs to tell the user about it.
 */
data class PreparedPaste(
    /** Key codes, each line ended by [PasteEncoder.newline]. */
    val keys: ByteArray,
    val lineCount: Int,
    /** Characters swapped for a plain ASCII lookalike (smart quotes, tabs...). */
    val convertedCount: Int,
    /** Characters the machine can't type, left out. */
    val droppedCount: Int,
    /** 1-based numbers of lines longer than [PasteEncoder.maxLineLength]. */
    val longLines: List<Int>,
    /** The first lines as they will be typed, for the preview. */
    val previewLines: List<String>
) {
    val charCount: Int get() = keys.size

    override fun equals(other: Any?): Boolean =
        other is PreparedPaste &&
            keys.contentEquals(other.keys) &&
            lineCount == other.lineCount &&
            convertedCount == other.convertedCount &&
            droppedCount == other.droppedCount &&
            longLines == other.longLines &&
            previewLines == other.previewLines

    override fun hashCode(): Int = keys.contentHashCode()
}

object PasteText {
    /** Longer pastes are refused: at Apple speed they would take minutes. */
    const val MAX_CHARS = 64 * 1024

    const val PREVIEW_LINES = 8

    private const val RETURN = '\r'

    /** Lookalikes coding agents and word processors like to use. */
    private val replacements: Map<Char, String> = buildMap {
        "\u2018\u2019\u201A\u201B\u2032\u00B4".forEach { put(it, "'") }
        "\u201C\u201D\u201E\u201F\u2033\u00AB\u00BB".forEach { put(it, "\"") }
        "\u2010\u2011\u2012\u2013\u2014\u2015\u2212".forEach { put(it, "-") }
        "\u00A0\u2002\u2003\u2007\u2009\u202F".forEach { put(it, " ") }
        put('\t', " ")
        put('\u2026', "...")
        put('\u2022', "*")
        put('\u00D7', "*")
        put('\u00F7', "/")
    }

    fun prepare(raw: String, uppercase: Boolean, encoder: PasteEncoder): PreparedPaste {
        val text = StringBuilder(raw.length)
        val keys = ByteArrayOutputStream(raw.length)
        fun endLine() {
            text.append(RETURN)
            keys.write(encoder.newline.toInt())
        }
        /** Types [s] if the machine can type all of it; false (nothing typed) if not. */
        fun typeIfTypable(s: String?): Boolean {
            val codes = s?.map { encoder.key(it) ?: return false } ?: return false
            text.append(s)
            codes.forEach { keys.write(it.toInt()) }
            return true
        }
        var converted = 0
        var dropped = 0
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            when {
                c == '\r' -> {
                    endLine()
                    if (i + 1 < raw.length && raw[i + 1] == '\n') i++
                }
                c == '\n' -> endLine()
                typeIfTypable((if (uppercase) c.uppercaseChar() else c).toString()) -> Unit
                typeIfTypable(replacements[c]) -> converted++
                else -> {
                    // A surrogate pair (e.g. an emoji) is one character to the user.
                    if (c.isHighSurrogate() && i + 1 < raw.length &&
                        raw[i + 1].isLowSurrogate()
                    ) i++
                    // Invisible formatting marks aren't worth reporting.
                    if (c != '\uFEFF' && c != '\u200B') dropped++
                }
            }
            i++
        }

        val typed = text.toString()
        val lines = typed.split(RETURN)
        // Text ending in a line break has no extra empty line after it.
        val realLines = if (typed.endsWith(RETURN)) lines.dropLast(1) else lines
        val longLines = realLines.mapIndexedNotNull { index, line ->
            if (line.length > encoder.maxLineLength) index + 1 else null
        }
        return PreparedPaste(
            keys = keys.toByteArray(),
            lineCount = if (typed.isEmpty()) 0 else realLines.size,
            convertedCount = converted,
            droppedCount = dropped,
            longLines = longLines,
            previewLines = realLines.take(PREVIEW_LINES)
        )
    }
}
