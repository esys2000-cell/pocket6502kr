package com.rainbowdev.pocket.core

/**
 * Where the machine's screen sits in the picture the app shows, as fractions of
 * the picture (0–1 across and down): all of it ([WHOLE]), or inside a border
 * the engine draws around it.
 */
data class ScreenArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    companion object {
        val WHOLE = ScreenArea(0f, 0f, 1f, 1f)
    }
}

/**
 * The machine's text screen as characters (INPUT → WORDS: tap a word on the picture),
 * as the engine reads it.
 *
 * Only real text is here: a text screen of [screenRows] rows, or its rows from
 * [firstRow] on (the lines under a mixed-mode picture). Text a game draws into the
 * graphics picture is not (TEXT_INPUT_RESEARCH.md). [area] is where the screen's
 * rows are in the picture a tap lands on.
 */
class TextGrid(
    val columns: Int,
    val screenRows: Int,
    val firstRow: Int,
    /** Rows [firstRow] to [screenRows] − 1, each [columns] characters. */
    private val rows: List<String>,
    private val area: ScreenArea = ScreenArea.WHOLE,
    /** The family's prompt characters (the Apple's `]` and `>`), dropped from a tapped word's ends. */
    private val prompts: String = ""
) {

    /** The line on screen row [row] (0 to [screenRows] − 1), or "" for graphics rows. */
    fun line(row: Int): String = rows.getOrNull(row - firstRow).orEmpty()

    /**
     * The word under [x], [y] (0–1 across and down the picture), lower case, or null
     * (also for a tap on the border around the screen, outside [area]).
     * A word is everything between spaces, so commands come whole (PR#6, $300, D1),
     * less the punctuation or [prompts] at either end (LAMP. → lamp, ]CATALOG → catalog).
     * Also looks one character either side, since fingers are wider than letters.
     */
    fun wordAt(x: Float, y: Float): String? {
        val across = (x - area.left) / (area.right - area.left)
        val down = (y - area.top) / (area.bottom - area.top)
        if (across < 0f || across >= 1f || down < 0f || down >= 1f) return null
        val row = (down * screenRows).toInt().coerceIn(0, screenRows - 1)
        if (row < firstRow) return null
        val text = line(row)
        val column = (across * columns).toInt().coerceIn(0, columns - 1)
        for (c in listOf(column, column - 1, column + 1)) {
            if (c !in text.indices || text[c] == ' ') continue
            var start = c
            while (start > 0 && text[start - 1] != ' ') start--
            var end = c
            while (end < text.lastIndex && text[end + 1] != ' ') end++
            val word = text.substring(start, end + 1).trim { it in PUNCTUATION || it in prompts }
            if (word.any { it.isLetterOrDigit() }) return word.lowercase()
        }
        return null
    }

    /** Every word on the screen (2+ letters), lower case, in reading order, once each. */
    fun words(): List<String> =
        rows.flatMap { WORD.findAll(it).map { m -> m.value.lowercase() }.toList() }.distinct()

    private companion object {
        val WORD = Regex("[A-Za-z]{2,}")
        /** Sentence punctuation, dropped from the ends of a tapped word. */
        const val PUNCTUATION = ".,!?;:\"'()"
    }
}
