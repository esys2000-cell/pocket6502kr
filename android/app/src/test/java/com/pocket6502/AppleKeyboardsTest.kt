package com.pocket6502

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyDef
import com.pocket6502.input.AppleKeyboards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleKeyboardsTest {
    @Test
    fun eachAppleHasItsOwnKeysOnce() {
        val iie = AppleKeyboards.keys(AppleKeyboardFamily.APPLE_IIE).map { it.action }
        val ii = AppleKeyboards.keys(AppleKeyboardFamily.APPLE_II).map { it.action }
        assertEquals(iie.distinct(), iie)
        assertEquals(ii.distinct(), ii)
        assertEquals(62, iie.size)
        assertEquals(56, ii.size)
        assertTrue("REPT" in ii && "REPT" !in iie)
        assertTrue("RESET" in ii && "RESET" in iie)
        for (key in listOf("TAB", "DEL", "CAPS", "OPEN_APPLE", "SOLID_APPLE", "↑", "↓")) {
            assertTrue(key, key in iie && key !in ii)
        }
        assertEquals(
            "SPACE",
            AppleKeyboards.keys(AppleKeyboardFamily.APPLE_II).single { it.action == "SPC" }.text
        )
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

