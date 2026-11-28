package com.rainbowdev.pocket.input.split

import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.has
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SPLIT's layers: which keys each strip shows. Its keys' presses are [com.rainbowdev.pocket.input.TouchKeysTest]'s. */
class SplitKeysTest {
    // --- Layers ----------------------------------------------------------------

    private fun everyKey(family: OrbKeyboard, letters: LetterLayout) = StripLayer.entries.flatMap { layer ->
        family.keys.split(layer, left = true, letters) + family.keys.split(layer, left = false, letters)
    }

    @Test
    fun everyLayerIsFifteenValidKeysAStrip() {
        for (f in OrbKeyboard.entries) for (letters in LetterLayout.entries) for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            val keys = f.keys.split(layer, left, letters)
            assertEquals("$f $letters $layer", 15, keys.size)
            assertTrue("$f $letters $layer: $keys", keys.all { it == NONE || f.has(it) })
        }
    }

    @Test
    fun everyKeyOfTheIIeIsOnALayerOrTheBottomRow() {
        val bottom = listOf(OrbKeyboard.FULL.keys.splitBackKey, "SPC", "RET")
        for (letters in LetterLayout.entries) {
            val all = everyKey(OrbKeyboard.FULL, letters) + bottom
            val missing = ('!'..'~').filter { !it.isLowerCase() && it.toString() !in all } +
                listOf("ESC", "TAB", "DEL", "CTRL", "LSHIFT", "CAPS", "ORB_A", "ORB_B", "↑", "↓", "←", "→")
                    .filter { it !in all }
            assertTrue("$letters missing: $missing", missing.isEmpty())
        }
    }

    @Test
    fun aToZEndsTheLettersWithTheKeysThatGoWithThem() {
        val full = OrbKeyboard.FULL
        val aToZ = LetterLayout.ALPHABET
        assertEquals(listOf("M", "CTRL", "ESC"), full.keys.split(StripLayer.LETTERS, left = true, aToZ).takeLast(3))
        assertEquals(listOf("Z", "LSHIFT", "CAPS"), full.keys.split(StripLayer.LETTERS, left = false, aToZ).takeLast(3))
        assertEquals(
            listOf("Z", "'", "REPT"),
            OrbKeyboard.SMALL.keys.split(StripLayer.LETTERS, left = false, aToZ).takeLast(3)
        )
    }

    @Test
    fun everyLetterLayoutHasTheKeysThatGoWithTheLetters() {
        for (letters in LetterLayout.entries) {
            val strips = OrbKeyboard.FULL.keys.let { it.split(StripLayer.LETTERS, true, letters) + it.split(StripLayer.LETTERS, false, letters) }
            assertEquals("$letters", listOf("CTRL", "ESC", "LSHIFT", "CAPS"), strips.filter { it.length > 1 })
        }
    }

    @Test
    fun theArrowsAreAnUpsideDownTAndASmallKeyboardKeepsItsTwoInTheSameCells() {
        val full = OrbKeyboard.FULL.keys.split(StripLayer.KEYS, left = true, LetterLayout.ALPHABET)
        assertEquals(listOf(NONE, "↑", NONE, "←", "↓", "→"), full.takeLast(6))
        val small = OrbKeyboard.SMALL.keys.split(StripLayer.KEYS, left = true, LetterLayout.ALPHABET)
        assertEquals("← and → where the full keyboard has them", listOf(NONE, NONE, NONE, "←", NONE, "→"), small.takeLast(6))
    }

    @Test
    fun theIIPlusHasRepeatAndNoIIeKeys() {
        val all = everyKey(OrbKeyboard.SMALL, LetterLayout.ALPHABET)
        assertTrue("REPT" in all)
        assertTrue("' stays on the letters", "'" in OrbKeyboard.SMALL.keys.split(StripLayer.LETTERS, left = false, LetterLayout.ALPHABET))
        for (iieOnly in listOf("TAB", "DEL", "CAPS", "ORB_A", "ORB_B", "↑", "↓", "LSHIFT")) {
            assertFalse(iieOnly, iieOnly in all)
        }
    }
}
