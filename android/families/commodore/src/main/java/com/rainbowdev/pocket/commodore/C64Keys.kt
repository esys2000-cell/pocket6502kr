package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyCap
import com.rainbowdev.pocket.core.KeyboardKeys
import com.rainbowdev.pocket.core.LEFT_DIGITS
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.RARE_CHARACTERS
import com.rainbowdev.pocket.core.RIGHT_DIGITS
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.arrowKeys
import com.rainbowdev.pocket.core.characters

/**
 * The C64's keys as the screen shows them, in the C64's own rows, with
 * F1, F3, F5 and F7 below (SHIFT gives F2, F4, F6 and F8) and its two
 * cursor keys, ↓ and → (SHIFT gives ↑ and ←).
 */
internal object C64Keys : KeyboardKeys() {
    /** The C64's ↑, ← and £ keys, which are these characters ([C64Keyboard]). */
    private val LABELS = mapOf("^" to "↑", "_" to "←", "\\" to "£")

    override val rows: List<List<KeyCap>> = listOf(
        keys("_1234567890+-\\") + listOf(KeyCap("CLR_HOME", "HOM"), KeyCap("DEL")),
        listOf(KeyCap("CTRL", "CTL", width = 1.5f)) + keys("QWERTYUIOP@*^") + KeyCap("RESTORE", "RST"),
        listOf(KeyCap("RUN_STOP", "R/S"), KeyCap("SHIFT_LOCK", "S/L")) + keys("ASDFGHJKL:;=") +
            KeyCap("RET", width = 1.5f),
        listOf(KeyCap("CBM", "C="), KeyCap("LSHIFT", "SHF", width = 1.3f)) + keys("ZXCVBNM,./") +
            listOf(KeyCap("RSHIFT", "SHF", width = 1.3f), KeyCap("↓"), KeyCap("→")),
        listOf(KeyCap("F1"), KeyCap("F3"), KeyCap("F5"), KeyCap("F7"), KeyCap("SPC", "SPACE", width = 6f))
    )

    /**
     * - LETTERS: as [LetterLayout] lays them, with CTRL RUN/STOP ⇧ C= in its spare
     *   cells (A–Z: CTRL and RUN/STOP on the left, ⇧ and C= on the right, by the thumbs).
     * - DIGITS: as WORDS.
     * - KEYS, the same in WORDS: F1, F3, RESTORE, F5, F7, CLR/HOME, SHIFT LOCK,
     *   RUN/STOP (as on ABC, for WORDS, whose ABC has punctuation there) and
     *   INST/DEL, then the cursor keys ([arrowKeys]), nearest the thumb.
     *   Right: the rarer characters the C64 has, in the lower rows.
     */
    override fun split(layer: StripLayer, left: Boolean, letters: LetterLayout): List<String> {
        val keys = when (layer) {
            StripLayer.LETTERS -> letters.strip(left, listOf("CTRL", "RUN_STOP", "LSHIFT", "CBM"))
            StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
            StripLayer.KEYS -> if (left) listOf(
                "F1", "F3", "RESTORE",
                "F5", "F7", "CLR_HOME",
                "SHIFT_LOCK", "RUN_STOP", "DEL"
            ) + arrowKeys() else List(3) { NONE } + characters(RARE_CHARACTERS)
        }
        return keys.map { if (it == NONE || C64Keyboard.strokeFor(it) != null) it else NONE }
    }

    /**
     * SHIFT and SHIFT LOCK as the Full keyboard has them, SHF and S/L: ⇧ would
     * read as one of the C64's up arrows (↑, CRSR↑), and SHIFT LOCK doesn't fit.
     */
    override fun splitLabel(action: String): String = when (action) {
        "LSHIFT", "SHIFT_LOCK" -> checkNotNull(capLabel(action)) { "$action has a key" }
        else -> super.splitLabel(action)
    }

    override fun name(action: String): String = when (action) {
        "SPC" -> "SPACE"
        "RET" -> "RETURN"
        "DEL" -> "INST/DEL"
        "RUN_STOP" -> "RUN/STOP"
        "CBM" -> "C="
        "CLR_HOME" -> "CLR/HOME"
        "SHIFT_LOCK" -> "SHIFT LOCK"
        "←", "→", "↑", "↓" -> "CRSR$action"
        else -> LABELS[action] ?: KeyActionRegistry.displayLabel(action)
    }

    private fun keys(characters: String) = characters.map {
        KeyCap(it.toString(), LABELS[it.toString()] ?: it.toString(), shifted = C64KeyTable.SHIFTED[it]?.toString())
    }
}
