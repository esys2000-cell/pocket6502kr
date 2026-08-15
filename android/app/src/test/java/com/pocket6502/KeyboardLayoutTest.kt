package com.pocket6502

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.input.KeyDef
import com.pocket6502.input.ViewportKeyboardLayoutLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutTest {
    @Test
    fun viewportLayoutAcceptsReptAction() {
        val layout = ViewportKeyboardLayoutLoader.parse(
            """
            {
              "schemaVersion": 2,
              "id": "apple2-test",
              "name": "Apple II test",
              "keyboardFamily": "APPLE_II",
              "canvas": {
                "width": 1,
                "height": 1,
                "keys": [{
                  "id": "rept",
                  "text": "REPT",
                  "action": "REPT",
                  "x": 0,
                  "y": 0
                }]
              }
            }
            """.trimIndent()
        )

        assertEquals("REPT", layout.keys.single().keyDef.action)
        assertEquals(AppleKeyboardFamily.APPLE_II, layout.keyboardFamily)
    }

    @Test
    fun actionRegistryOwnsSemanticsIndependentlyOfDisplayText() {
        val escape = KeyDef("escape-key", "ESCAPE", action = "ESC")
        val letter = KeyDef("letter-a", "Alpha", action = "A")

        assertTrue(KeyActionRegistry.isValid(escape.action))
        assertTrue(
            KeyActionRegistry.metadata(escape.action)!!.belongsInSpecialPalette
        )
        assertFalse(
            KeyActionRegistry.metadata(letter.action)!!.belongsInSpecialPalette
        )
        assertFalse(KeyActionRegistry.isValid("ESCAPE"))
        assertTrue(
            KeyActionRegistry.isSupported("REPT", AppleKeyboardFamily.APPLE_II)
        )
        assertFalse(
            KeyActionRegistry.isSupported("REPT", AppleKeyboardFamily.APPLE_IIE)
        )
        assertTrue(
            KeyActionRegistry.isSupported("CAPS", AppleKeyboardFamily.APPLE_IIE)
        )
        assertFalse(
            KeyActionRegistry.isSupported("CAPS", AppleKeyboardFamily.APPLE_II)
        )
    }
}

