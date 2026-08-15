package com.pocket6502.input

/**
 * US Apple IIe keycap shift pairs for dual-legend rendering.
 * Only keys whose printed glyph changes under Shift.
 */
object ShiftLegends {
    private val byBase = mapOf(
        "1" to "!",
        "2" to "@",
        "3" to "#",
        "4" to "$",
        "5" to "%",
        "6" to "^",
        "7" to "&",
        "8" to "*",
        "9" to "(",
        "0" to ")",
        "-" to "_",
        "=" to "+",
        "[" to "{",
        "]" to "}",
        "\\" to "|",
        ";" to ":",
        "'" to "\"",
        "," to "<",
        "." to ">",
        "/" to "?",
        "`" to "~"
    )

    fun shiftOf(baseLabel: String): String? = byBase[baseLabel]
}
