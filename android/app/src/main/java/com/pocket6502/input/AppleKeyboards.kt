package com.pocket6502.input

/**
 * The keys on the Apple's own keyboard, as [KeyDef]s: what the TOUCHSCREEN editor
 * offers to place. One keyboard, the IIe's, row by row; each family has the keys of it
 * that [KeyActionRegistry] says it supports (a II / II+: no TAB, DEL, CAPS, OA, SA, ↑ ↓,
 * but REPT), named as on its keyboard (the IIgs's Solid Apple is OPTION).
 */
object AppleKeyboards {
    private val ROWS = listOf(
        listOf("ESC") + characters("1234567890-=") + listOf("DEL", "REPT", "RESET"),
        listOf("TAB") + characters("QWERTYUIOP[]\\"),
        listOf("CTRL") + characters("ASDFGHJKL;'") + listOf("RET"),
        listOf("LSHIFT") + characters("ZXCVBNM,./") + listOf("RSHIFT"),
        listOf("CAPS", "OPEN_APPLE", "SOLID_APPLE", "SPC", "←", "→", "↑", "↓")
    )

    /** What a key says on the Apple's keyboard, where it isn't its action. */
    private fun capsText(action: String, family: AppleKeyboardFamily): String = when (action) {
        "LSHIFT", "RSHIFT" -> "SHIFT"
        "OPEN_APPLE" -> "OA"
        "SOLID_APPLE" -> family.solidAppleLabel
        "SPC" -> "SPACE"
        else -> action
    }

    /** The keys of [family]'s keyboard, row by row. */
    fun keys(family: AppleKeyboardFamily): List<KeyDef> = ROWS.flatten()
        .filter { KeyActionRegistry.isSupported(it, family) }
        .map { KeyDef(id = it, text = capsText(it, family), action = it) }

    private fun characters(keys: String) = keys.map(Char::toString)
}
