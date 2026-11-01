package com.pocket6502.words

import org.junit.Assert.assertEquals
import org.junit.Test

class KeypadTest {

    @Test
    fun keypadCoversTheAlphabetOnce() {
        assertEquals(8, Keypad.GROUPS.size)
        assertEquals(('A'..'Z').toList(), Keypad.GROUPS.joinToString("").toList().sorted())
    }

    @Test
    fun lettersFindTheirKey() {
        assertEquals(0, Keypad.groupOf('a'))
        assertEquals(7, Keypad.groupOf('Z'))
        assertEquals(-1, Keypad.groupOf('5'))
    }
}
