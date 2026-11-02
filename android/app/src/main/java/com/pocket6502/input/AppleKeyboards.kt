package com.pocket6502.input

/**
 * The keys on the Apple's own keyboard, as [KeyDef]s: what the TOUCHSCREEN editor
 * offers to place. One keyboard, the IIe's, row by row; a II / II+ has the keys of it
 * that [KeyActionRegistry] says it supports (no TAB, DEL, CAPS, OA, SA, ↑ ↓), and REPT.
 */
object AppleKeyboards {
    private val ROWS = listOf(
        listOf("ESC") + characters("1234567890-=") + listOf("DEL", "REPT"),
        listOf("TAB") + characters("QWERTYUIOP[]\\"),
        listOf("CTRL") + characters("ASDFGHJKL;'") + listOf("RET"),
        listOf("LSHIFT") + characters("ZXCVBNM,./") + listOf("RSHIFT"),
        listOf("CAPS", "OPEN_APPLE", "SOLID_APPLE", "SPC", "←", "→", "↑", "↓")
    )

    /** What a key says on the Apple's keyboard, where it isn't its action. */
    private val CAPS_TEXT = mapOf(
        "LSHIFT" to "SHIFT",
        "RSHIFT" to "SHIFT",
        "OPEN_APPLE" to "OA",
        "SOLID_APPLE" to "SA",
        "SPC" to "SPACE"
    )

    /** The keys of [family]'s keyboard, row by row. */
    fun keys(family: AppleKeyboardFamily): List<KeyDef> = ROWS.flatten()
        .filter { KeyActionRegistry.isSupported(it, family) }
        .map { KeyDef(id = it, text = CAPS_TEXT[it] ?: it, action = it) }

    private fun characters(keys: String) = keys.map(Char::toString)
}
