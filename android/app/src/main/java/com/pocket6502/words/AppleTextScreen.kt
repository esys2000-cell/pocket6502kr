package com.pocket6502.words

/**
 * The Apple's text screen as characters (INPUT → WORDS: tap a word on the picture).
 * Built from [com.pocket6502.core.EmulatorBridgeApi.nativeReadTextScreen].
 *
 * Only real text is here: text mode (24 rows) or the 4 lines under a mixed-mode
 * picture. Text a game draws into the graphics picture is not (TEXT_INPUT_RESEARCH.md).
 */
class AppleTextScreen(val columns: Int, val firstRow: Int, private val rows: List<String>) {

    /** The line on screen row [row] (0–23), or "" for graphics rows. */
    fun line(row: Int): String = rows.getOrNull(row - firstRow).orEmpty()

    /**
     * The word under [x], [y] (0–1 across and down the picture), lower case, or null.
     * A word is everything between spaces, so commands come whole (PR#6, $300, D1),
     * less the punctuation at either end (LAMP. → lamp, ]CATALOG → catalog).
     * Also looks one character either side, since fingers are wider than letters.
     */
    fun wordAt(x: Float, y: Float): String? {
        val row = (y * ROWS).toInt().coerceIn(0, ROWS - 1)
        if (row < firstRow) return null
        val text = line(row)
        val column = (x * columns).toInt().coerceIn(0, columns - 1)
        for (c in listOf(column, column - 1, column + 1)) {
            if (c !in text.indices || text[c] == ' ') continue
            var start = c
            while (start > 0 && text[start - 1] != ' ') start--
            var end = c
            while (end < text.lastIndex && text[end + 1] != ' ') end++
            val word = text.substring(start, end + 1).trim { it in TRIMMED }
            if (word.any { it.isLetterOrDigit() }) return word.lowercase()
        }
        return null
    }

    /** Every word on the screen (2+ letters), lower case, in reading order, once each. */
    fun words(): List<String> =
        rows.flatMap { WORD.findAll(it).map { m -> m.value.lowercase() }.toList() }.distinct()

    companion object {
        const val ROWS = 24
        private val WORD = Regex("[A-Za-z]{2,}")
        /** Prompts and sentence punctuation, dropped from the ends of a tapped word. */
        private const val TRIMMED = "]>.,!?;:\"'()"
        const val MIXED_FIRST_ROW = 20
        private const val TEXT_MODE = 1
        private const val MIXED = 2

        /** From [flags, columns, 24 × columns bytes]; null when there's no text to read. */
        fun from(raw: IntArray?): AppleTextScreen? {
            if (raw == null || raw.size < 2) return null
            val flags = raw[0]
            val columns = raw[1]
            if (columns <= 0 || raw.size < 2 + ROWS * columns) return null
            val firstRow = when {
                flags and TEXT_MODE != 0 -> 0
                flags and MIXED != 0 -> MIXED_FIRST_ROW
                else -> return null
            }
            val rows = (firstRow until ROWS).map { row ->
                buildString {
                    for (x in 0 until columns) append(char(raw[2 + row * columns + x]))
                }
            }
            return AppleTextScreen(columns, firstRow, rows)
        }

        /**
         * One screen byte as a character. Normal ($80–$FF) is ASCII with the high bit
         * set; inverse ($00–$3F) and flashing ($40–$7F) are the same letters, shown
         * differently. MouseText on an enhanced IIe reads as letters too; harmless here.
         */
        fun char(byte: Int): Char {
            val b = byte and 0xFF
            val code = when {
                b >= 0x80 -> b and 0x7F
                else -> (b and 0x3F).let { if (it < 0x20) it + 0x40 else it }
            }
            return if (code in 0x20..0x7E) code.toChar() else ' '
        }
    }
}
