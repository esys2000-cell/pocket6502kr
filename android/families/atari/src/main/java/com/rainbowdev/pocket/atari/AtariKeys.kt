package com.rainbowdev.pocket.atari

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
 * The Atari's keys as the screen shows them: the XL's rows, then SPACE
 * with the console keys HELP, START, SELECT, OPTION and RESET, which sit
 * beside the keyboard on the XL. What SHIFT and CTRL give that isn't a
 * character (CLEAR, INSERT, DELETE, the cursor arrows) is on the keys'
 * fronts ([AtariFronts]).
 */
internal object AtariKeys : KeyboardKeys() {
    /** The console keys, in the XL's order down its side. */
    private val CONSOLE = listOf("HELP", "START", "SELECT", "OPTION", "RESET")

    override val rows: List<List<KeyCap>> = listOf(
        listOf(KeyCap("ESC")) + keys("1234567890<>") + listOf(KeyCap("DEL", "BACK S", width = 1.5f), KeyCap("BREAK", "BRK")),
        listOf(KeyCap("TAB", width = 1.5f)) + keys("QWERTYUIOP-=") + KeyCap("RET", "RETURN", width = 1.5f),
        listOf(KeyCap("CTRL", "CTL", width = 1.5f)) + keys("ASDFGHJKL;+*") + KeyCap("CAPS", width = 1.5f),
        listOf(KeyCap("LSHIFT", "SHF", width = 2f)) + keys("ZXCVBNM,./") + listOf(KeyCap("RSHIFT", "SHF", width = 2f), KeyCap("INVERSE", "INV")),
        listOf(KeyCap("SPC", "SPACE", width = 7f)) + CONSOLE.map { KeyCap(it, width = 1.6f) }
    )

    /**
     * - LETTERS: as [LetterLayout] lays them, with CTRL ESC ⇧ CAPS in its spare cells.
     * - DIGITS: as WORDS, those the Atari has.
     * - KEYS, the same in WORDS: the console keys, then RESET's row (HELP,
     *   BREAK), TAB, INVERSE and BACK S, then `<` `>` ESC above SHIFT CAPS CTRL,
     *   so CLEAR and INSERT are a reach away (ESC and CAPS as on ABC, for WORDS,
     *   whose ABC has punctuation there). Right: the rarer characters the Atari
     *   has, then its arrows ([AtariKeyboard.ARROWS], CTRL with `- = + *`) as
     *   the other machines' cursor keys ([arrowKeys]).
     */
    override fun split(layer: StripLayer, left: Boolean, letters: LetterLayout): List<String> {
        val keys = when (layer) {
            StripLayer.LETTERS -> letters.strip(left, listOf("CTRL", "ESC", "LSHIFT", "CAPS"))
            StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
            StripLayer.KEYS -> if (left) listOf(
                "START", "SELECT", "OPTION",
                "RESET", "HELP", "BREAK",
                "TAB", "INVERSE", "DEL",
                "<", ">", "ESC",
                "LSHIFT", "CAPS", "CTRL"
            ) else rareCharactersAboveArrows { AtariKeyboard.strokeFor(it) != null } + arrowKeys(cursor = AtariKeyboard.ARROWS)
        }
        return keys.map { if (it == NONE || AtariKeyboard.strokeFor(it) != null) it else NONE }
    }

    /** It has no ←: BACK S goes back over a character instead. */
    override val splitBackKey: String = "DEL"

    override fun name(action: String): String = when (action) {
        "SPC" -> "SPACE"
        "RET" -> "RETURN"
        "DEL" -> "BACK S"
        "INVERSE" -> "INVERSE (the Atari key)"
        AtariKeyboard.ARROWS.up -> "↑"
        AtariKeyboard.ARROWS.down -> "↓"
        AtariKeyboard.ARROWS.left -> "←"
        AtariKeyboard.ARROWS.right -> "→"
        else -> KeyActionRegistry.displayLabel(action)
    }

    private fun keys(characters: String) = characters.map {
        KeyCap(it.toString(), shifted = AtariKeyTable.SHIFTED[it]?.toString())
    }
}
