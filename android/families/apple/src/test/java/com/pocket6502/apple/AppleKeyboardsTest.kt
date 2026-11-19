package com.pocket6502.apple

import com.pocket6502.apple.input.AppleKeyboardFamily
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.has
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleKeyboardsTest {
    @Test
    fun eachAppleHasItsOwnKeysOnce() {
        val iie = AppleKeyboardFamily.APPLE_IIE.keys.paletteKeys.map { it.action }
        val ii = AppleKeyboardFamily.APPLE_II.keys.paletteKeys.map { it.action }
        assertEquals(iie.distinct(), iie)
        assertEquals(ii.distinct(), ii)
        assertEquals(63, iie.size)
        assertEquals(56, ii.size)
        assertTrue("REPT" in ii && "REPT" !in iie)
        assertTrue("RESET" in ii && "RESET" in iie)
        for (key in listOf("TAB", "DEL", "CAPS", "OPEN_APPLE", "SOLID_APPLE", "↑", "↓")) {
            assertTrue(key, key in iie && key !in ii)
        }
        assertEquals(
            "SPACE",
            AppleKeyboardFamily.APPLE_II.keys.paletteKeys.single { it.action == "SPC" }.text
        )
    }

    @Test
    fun theFullKeyboardsRowsAreKeysItHasEachOnce() {
        for (family in AppleKeyboardFamily.entries) {
            val actions = family.keys.rows.flatten().map { it.action }
            assertEquals("$family", actions.distinct(), actions)
            assertTrue("$family: ${actions.filterNot(family::has)}", actions.all(family::has))
        }
    }

    @Test
    fun actionRegistryOwnsSemanticsIndependentlyOfDisplayText() {
        val escape = KeyDef("escape-key", "ESCAPE", action = "ESC")
        val letter = KeyDef("letter-a", "Alpha", action = "A")

        assertTrue(AppleKeyboardFamily.APPLE_IIE.has(escape.action))
        assertTrue(
            AppleKeyboardFamily.APPLE_IIE.actions.metadata(escape.action)!!.belongsInSpecialPalette
        )
        assertFalse(
            AppleKeyboardFamily.APPLE_IIE.actions.metadata(letter.action)!!.belongsInSpecialPalette
        )
        assertFalse(AppleKeyboardFamily.APPLE_IIE.has("ESCAPE"))
        assertTrue(
            AppleKeyboardFamily.APPLE_II.has("REPT")
        )
        assertFalse(
            AppleKeyboardFamily.APPLE_IIE.has("REPT")
        )
        assertTrue(
            AppleKeyboardFamily.APPLE_IIE.has("CAPS")
        )
        assertFalse(
            AppleKeyboardFamily.APPLE_II.has("CAPS")
        )
    }

    @Test
    fun noKeyboardHasAnActionTheRegistryDoesntKnow() {
        for (family in AppleKeyboardFamily.entries) {
            assertFalse(family.has("ESCAPE"))
            assertFalse(family.has(null))
        }
    }

    @Test
    fun theStoredIdIsTheEnumNameSoProfilesReadAsBefore() {
        for (family in AppleKeyboardFamily.entries) assertEquals(family.name, family.id)
    }
}

