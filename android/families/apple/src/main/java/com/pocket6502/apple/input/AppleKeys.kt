package com.pocket6502.apple.input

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
import com.rainbowdev.pocket.core.has

/**
 * The keys of [family]'s keyboard as the screen shows them. A II / II+ has no
 * TAB, DEL, CAPS, `, Open or Solid Apple, ↑ or ↓, but has REPT; the IIgs's
 * Solid Apple is OPTION.
 */
internal class AppleKeys(private val family: AppleKeyboardFamily) : KeyboardKeys() {
    override val rows: List<List<KeyCap>> = if (family.hasLowerCase) listOf(
        listOf(KeyCap("ESC")) + keys("1234567890-=") + listOf(KeyCap("DEL", width = 1.5f), KeyCap("RESET")),
        listOf(KeyCap("TAB", width = 1.5f)) + keys("QWERTYUIOP[]\\"),
        listOf(CTRL) + keys("ASDFGHJKL;'") + RETURN,
        listOf(LEFT_SHIFT) + keys("ZXCVBNM,./") + RIGHT_SHIFT,
        listOf(KeyCap("CAPS", "CAP")) + keys("`") + listOf(
            KeyCap("OPEN_APPLE", "OA"), SPACE, KeyCap("SOLID_APPLE", family.solidAppleLabel),
            KeyCap("←"), KeyCap("→"), KeyCap("↓"), KeyCap("↑")
        )
    ) else listOf(
        listOf(KeyCap("ESC")) + keys("1234567890-=") + listOf(KeyCap("REPT"), KeyCap("RESET")),
        keys("QWERTYUIOP[]\\"),
        listOf(CTRL) + keys("ASDFGHJKL;'") + RETURN,
        listOf(LEFT_SHIFT) + keys("ZXCVBNM,./") + RIGHT_SHIFT,
        listOf(SPACE, KeyCap("←"), KeyCap("→"))
    )

    /**
     * - LETTERS: as [LetterLayout] lays them, with CTRL ESC ⇧ CAPS in its spare cells (A–Z:
     *   CTRL ESC by M on the left, ⇧ CAPS by Z on the right, by the thumbs). ⇧ types a
     *   capital with CAPS LOCK off. A II / II+ has no lower case: ' instead of ⇧, REPT
     *   instead of CAPS. (. , ? ' are on DIGITS.)
     * - DIGITS: as WORDS.
     * - KEYS, the same in WORDS: ESC CAPS RESET (with CTRL from the letters; ESC and CAPS
     *   as on ABC, for WORDS, whose ABC has punctuation there), TAB ^C ^S (break and pause
     *   have their own keys), OA SA DEL, then the arrows ([arrowKeys]), nearest the thumb.
     *   Right: the 12 rarer characters, in the lower rows.
     */
    override fun split(layer: StripLayer, left: Boolean, letters: LetterLayout): List<String> {
        val keys = when (layer) {
            StripLayer.LETTERS -> letters.strip(left, listOf("CTRL", "ESC") + if (family.hasLowerCase) listOf("LSHIFT", "CAPS") else listOf("'", "REPT"))
            StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
            StripLayer.KEYS -> if (left) listOf(
                "ESC", "CAPS", "RESET",
                "TAB", KeyActionRegistry.ctrlAction('C'), KeyActionRegistry.ctrlAction('S'),
                "OPEN_APPLE", "SOLID_APPLE", "DEL"
            ) + arrowKeys() else List(3) { NONE } + characters(RARE_CHARACTERS)
        }
        return keys.map { if (it == NONE || family.has(it)) it else NONE }
    }

    override fun name(action: String): String = when (action) {
        "SPC" -> "SPACE"
        "RET" -> "RETURN"
        "OPEN_APPLE" -> "OA"
        "SOLID_APPLE" -> family.solidAppleLabel
        else -> KeyActionRegistry.displayLabel(action)
    }

    private companion object {
        val CTRL = KeyCap("CTRL", "CTL", width = 1.3f)
        val RETURN = KeyCap("RET", width = 1.5f)
        val LEFT_SHIFT = KeyCap("LSHIFT", "SHF", width = 1.3f)
        val RIGHT_SHIFT = KeyCap("RSHIFT", "SHF", width = 1.3f)
        val SPACE = KeyCap("SPC", "SPACE", width = 4f)

        /** What SHIFT types on each key, as on the IIe's keyboard (the II's share it here). */
        val SHIFTED = "1234567890-=[]\\;',./`".zip("!@#$%^&*()_+{}|:\"<>?~").toMap()

        fun keys(characters: String) = characters.map { KeyCap(it.toString(), shifted = SHIFTED[it]?.toString()) }
    }
}
