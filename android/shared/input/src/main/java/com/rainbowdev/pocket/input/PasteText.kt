package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.PasteEncoder
import com.rainbowdev.pocket.core.PasteRead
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
    /** Codes written the machine's way that it hasn't got ("{FOO}"), left out: each once, in the order met. */
    val unknownCodes: List<String>,
    /** 1-based numbers of lines whose keys are more than [PasteEncoder.maxLineLength]. */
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
            unknownCodes == other.unknownCodes &&
            longLines == other.longLines &&
            previewLines == other.previewLines

    override fun hashCode(): Int = keys.contentHashCode()
}

object PasteText {
    /** Longer pastes are refused: at Apple speed they would take minutes. */
    const val MAX_CHARS = 64 * 1024

    const val PREVIEW_LINES = 8

    /** Formatting marks a paste carries unseen: the byte order mark and the zero-width space. */
    private val INVISIBLE = setOf(0xFEFF, 0x200B)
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

    /** [raw] as [encoder] types it, its switch [switchOn] ([PasteEncoder.switch]). */
    fun prepare(raw: String, switchOn: Boolean, encoder: PasteEncoder): PreparedPaste {
        val keys = ByteArrayOutputStream(raw.length)
        val lines = mutableListOf<Line>()
        var line = Line()
        fun endLine() {
            keys.write(encoder.newline.toInt())
            lines += line
            line = Line()
        }
        fun type(read: PasteRead.Keys) {
            line.shown.append(read.shown)
            line.keys += read.codes.size
            read.codes.forEach { keys.write(it.toInt()) }
        }
        /** Types all of [s], if the machine reads it all as keys; false (nothing typed) if not. */
        fun typeAll(s: String): Boolean {
            val pieces = generateSequence(0 to encoder.read(s, 0, switchOn)) { (at, read) ->
                (at + read.length).takeIf { it < s.length }?.let { it to encoder.read(s, it, switchOn) }
            }.map { it.second }.toList()
            if (!pieces.all { it is PasteRead.Keys }) return false
            pieces.forEach { type(it as PasteRead.Keys) }
            return true
        }
        var converted = 0
        var dropped = 0
        val unknown = LinkedHashSet<String>()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\r' || c == '\n') {
                endLine()
                i += if (c == '\r' && raw.getOrNull(i + 1) == '\n') 2 else 1
                continue
            }
            val read = encoder.read(raw, i, switchOn)
            when {
                read is PasteRead.Keys -> type(read)
                read is PasteRead.Unknown -> unknown += read.code
                replacements[c]?.let(::typeAll) == true -> converted++
                // Invisible formatting marks aren't worth reporting.
                read is PasteRead.Untypable && read.character !in INVISIBLE -> dropped++
            }
            i += read.length
        }
        if (line.keys > 0 || line.shown.isNotEmpty()) lines += line

        return PreparedPaste(
            keys = keys.toByteArray(),
            lineCount = lines.size,
            convertedCount = converted,
            droppedCount = dropped,
            unknownCodes = unknown.toList(),
            longLines = lines.withIndex().filter { it.value.keys > encoder.maxLineLength }.map { it.index + 1 },
            previewLines = lines.take(PREVIEW_LINES).map { it.shown.toString() }
        )
    }

    /** One line of the paste: what the preview shows, and how many keys it types. */
    private class Line {
        val shown = StringBuilder()
        var keys = 0
    }
}
