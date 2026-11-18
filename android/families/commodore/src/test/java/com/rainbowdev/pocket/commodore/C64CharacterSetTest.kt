package com.rainbowdev.pocket.commodore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The C64's two character sets: which character each screen code is in each. */
class C64CharacterSetTest {
    private val upper = C64CharacterSet.UPPER_GRAPHICS
    private val lower = C64CharacterSet.LOWER_UPPER

    @Test
    fun upperCaseHasCapitalsThenGraphics() {
        assertEquals('H', upper.character(8))
        assertEquals('£', upper.character(28))
        assertNull("\$42: a graphic", upper.character(66))
    }

    @Test
    fun lowerCaseHasSmallLettersThenCapitals() {
        assertEquals('h', lower.character(8))
        assertEquals('B', lower.character(66))
        assertNull("\$5B: a graphic in both", lower.character(91))
    }

    @Test
    fun aReversedLetterIsTheLetter() {
        assertEquals('A', upper.character(0x81))
    }

    @Test
    fun extendedColourKeepsTheLowSixBits() {
        assertEquals('A', upper.character(0x41, extendedColour = true))
    }
}
