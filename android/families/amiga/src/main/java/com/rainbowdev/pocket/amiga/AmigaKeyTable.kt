package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.KeyStroke
import com.rainbowdev.pocket.libretro.TypingTable

/** The Amiga's keys, as PUAE's keymap reads them ([AmigaKeyboard]). */
internal object AmigaKeyTable {
    /** F1 to F10, the Amiga's row of function keys. */
    val FUNCTION_KEYS = (1..10).map { "F$it" }

    /** The keys with names, not characters. */
    val NAMED: Map<String, KeyStroke> = (mapOf(
        "SPC" to Retrok.SPACE,
        "RET" to Retrok.RETURN,
        "DEL" to Retrok.BACKSPACE,
        "DELETE" to Retrok.DELETE,
        "ESC" to Retrok.ESCAPE,
        "TAB" to Retrok.TAB,
        "CTRL" to Retrok.LCTRL,
        "LSHIFT" to Retrok.LSHIFT,
        "RSHIFT" to Retrok.RSHIFT,
        "CAPS" to Retrok.CAPSLOCK,
        "LALT" to Retrok.LALT,
        "RALT" to Retrok.RALT,
        "LAMIGA" to Retrok.LSUPER,
        "RAMIGA" to Retrok.RSUPER,
        "HELP" to Retrok.HELP,
        "↑" to Retrok.UP,
        "↓" to Retrok.DOWN,
        "←" to Retrok.LEFT,
        "→" to Retrok.RIGHT
    ) + FUNCTION_KEYS.mapIndexed { i, key -> key to Retrok.F1 + i }).mapValues { KeyStroke(it.value) }

    /** The key each character key is, by what it types unshifted (a US A500's). */
    private val UNSHIFTED: Map<Char, Int> =
        ('a'..'z').associateWith { Retrok.A + (it - 'a') } +
            ('0'..'9').associateWith { Retrok.ZERO + (it - '0') } +
            "`-=\\[];',./ ".associateWith { it.code }

    /** What SHIFT types on each character key, by what it types unshifted. */
    val SHIFTED: Map<Char, Char> = "`1234567890-=\\[];',./".zip("~!@#$%^&*()_+|{}:\"<>?").toMap()

    /** Every character the Amiga's keys type, and its keys: a capital is its letter with SHIFT. */
    val CHARACTERS: Map<Char, KeyStroke> =
        UNSHIFTED.mapValues { KeyStroke(it.value) } +
            SHIFTED.entries.associate { (key, shifted) -> shifted to KeyStroke(UNSHIFTED.getValue(key), Retrok.LSHIFT) } +
            ('A'..'Z').associateWith { KeyStroke(UNSHIFTED.getValue(it.lowercaseChar()), Retrok.LSHIFT) }

    /** A paste's end of line: RETURN. */
    const val NEWLINE = '\n'.code

    /** How each ASCII code a paste gives ([AmigaPaste]) is typed: its character's keys, [NEWLINE] RETURN. */
    val TYPING: TypingTable = TypingTable.of(
        CHARACTERS.entries.associate { (character, stroke) -> character.code to stroke } + (NEWLINE to KeyStroke(Retrok.RETURN))
    )
}

/** libretro's key codes (libretro.h) that the Amiga's keys use. */
internal object Retrok {
    const val BACKSPACE = 8
    const val TAB = 9
    const val RETURN = 13
    const val ESCAPE = 27
    const val SPACE = 32
    const val ZERO = 48
    const val A = 97
    const val DELETE = 127
    const val UP = 273
    const val DOWN = 274
    const val RIGHT = 275
    const val LEFT = 276
    const val INSERT = 277
    const val HOME = 278
    const val END = 279
    const val PAGEUP = 280
    const val PAGEDOWN = 281
    const val F1 = 282
    const val CAPSLOCK = 301
    const val RSHIFT = 303
    const val LSHIFT = 304
    const val RCTRL = 305
    const val LCTRL = 306
    const val RALT = 307
    const val LALT = 308
    const val LSUPER = 311
    const val RSUPER = 312
    const val HELP = 315
}
