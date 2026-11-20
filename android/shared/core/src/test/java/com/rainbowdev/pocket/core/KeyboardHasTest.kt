package com.rainbowdev.pocket.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [KeyboardLayout.has]: the one rule for whether a keyboard has a key, the same for every machine. */
class KeyboardHasTest {
    @Test
    fun aKeyboardHasTheCharactersItTypes() {
        "A1/?@".forEach { assertTrue("the Orb types $it", OrbKeyboard.SMALL.has(it.toString())) }
    }

    @Test
    fun aCharacterAKeyboardCantTypeIsNoKeyOfIt() {
        KitKeyboard.MISSING.forEach { missing ->
            assertTrue("the Orb has $missing", OrbKeyboard.SMALL.has(missing.toString()))
            assertFalse("the Kit has no key for $missing, though its keys are the Orb's", KitKeyboard.has(missing.toString()))
        }
    }

    @Test
    fun aKeyboardHasItsNamedKeysAndNoOthers() {
        assertTrue("RET is one of its named keys", KitKeyboard.has("RET"))
        assertFalse("no keyboard has a key called ESCAPE", KitKeyboard.has("ESCAPE"))
        assertFalse("nothing is no key", KitKeyboard.has(null))
    }
}
