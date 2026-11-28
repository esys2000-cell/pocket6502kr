package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyCap
import com.rainbowdev.pocket.core.KeyboardKeys
import com.rainbowdev.pocket.core.LEFT_DIGITS
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.RIGHT_DIGITS
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.arrowKeys
import com.rainbowdev.pocket.core.characters
import com.rainbowdev.pocket.core.rareCharactersAboveArrows

/**
 * The Amiga's keys as the screen shows them: the A500's main block, its
 * function keys on top with DEL and HELP, and its cursor keys beside the
 * bottom rows. Its keypad isn't shown.
 */
internal object AmigaKeys : KeyboardKeys() {
    override val rows: List<List<KeyCap>> = listOf(
        listOf(KeyCap("ESC")) + AmigaKeyTable.FUNCTION_KEYS.map { KeyCap(it) } + listOf(KeyCap("DELETE", "DEL"), KeyCap("HELP")),
        keys("`1234567890-=\\") + KeyCap("DEL", "BKSP", width = 1.5f),
        listOf(KeyCap("TAB", width = 1.5f)) + keys("QWERTYUIOP[]") + KeyCap("RET", "RETURN", width = 1.5f),
        listOf(KeyCap("CTRL", "CTL"), KeyCap("CAPS")) + keys("ASDFGHJKL;'") + KeyCap("↑"),
        listOf(KeyCap("LSHIFT", "SHF", width = 2f)) + keys("ZXCVBNM,./") + listOf(KeyCap("RSHIFT", "SHF", width = 1.5f), KeyCap("←"), KeyCap("→")),
        listOf(KeyCap("LALT", "ALT"), KeyCap("LAMIGA", "A"), KeyCap("SPC", "SPACE", width = 7f), KeyCap("RAMIGA", "A"), KeyCap("RALT", "ALT"), KeyCap("↓"))
    )

    /**
     * - LETTERS: as [LetterLayout] lays them, with CTRL ESC ⇧ CAPS in its spare cells.
     * - DIGITS: as WORDS, those the Amiga has.
     * - KEYS, the same in WORDS. Left: the function keys, HELP and DEL, the
     *   Amiga keys and ALT, TAB. Right: 9 of the rarer characters (no room for
     *   `{ } |`), then the cursor keys ([arrowKeys]) with ESC and CAPS beside ↑
     *   (as on ABC, for WORDS, whose ABC has punctuation there).
     */
    override fun split(layer: StripLayer, left: Boolean, letters: LetterLayout): List<String> {
        val keys = when (layer) {
            StripLayer.LETTERS -> letters.strip(left, listOf("CTRL", "ESC", "LSHIFT", "CAPS"))
            StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
            StripLayer.KEYS -> if (left) listOf(
                "F1", "F2", "F3",
                "F4", "F5", "F6",
                "F7", "F8", "F9",
                "F10", "HELP", "DELETE",
                "LAMIGA", "LALT", "TAB"
            ) else rareCharactersAboveArrows { AmigaKeyboard.strokeFor(it) != null } + arrowKeys(besideUp = "ESC" to "CAPS")
        }
        return keys.map { if (it == NONE || AmigaKeyboard.strokeFor(it) != null) it else NONE }
    }

    override fun name(action: String): String = when (action) {
        "SPC" -> "SPACE"
        "RET" -> "RETURN"
        "DEL" -> "BACKSPACE"
        "DELETE" -> "DEL"
        "LALT" -> "LEFT ALT"
        "RALT" -> "RIGHT ALT"
        "LAMIGA" -> "LEFT AMIGA"
        "RAMIGA" -> "RIGHT AMIGA"
        else -> KeyActionRegistry.displayLabel(action)
    }

    /** Character keys: a letter's action and top its capital; any other key with what SHIFT types above. */
    private fun keys(characters: String) = characters.map {
        KeyCap(it.toString(), shifted = AmigaKeyTable.SHIFTED[it]?.toString())
    }
}
