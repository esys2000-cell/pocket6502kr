package com.rainbowdev.pocket.libretro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** A stroke is checked when it's made, and its code is the host's (strokes.h). */
class KeyStrokeTest {
    @Test
    fun aKeysCodeIsItsRetrokCode() {
        assertEquals(97, KeyStroke(97).code)
    }

    @Test
    fun aModifierGoesAboveTheKeyInTheCode() {
        assertEquals(49 or (304 shl 16), KeyStroke(key = 49, modifier = 304).code)
    }

    @Test
    fun keysMustBeRetrokCodes() {
        assertThrows(IllegalArgumentException::class.java) { KeyStroke(324) }
        assertThrows(IllegalArgumentException::class.java) { KeyStroke(97, modifier = -1) }
    }

    @Test
    fun aModifierNeedsAKey() {
        assertThrows(IllegalArgumentException::class.java) { KeyStroke(0, modifier = 304) }
    }
}
