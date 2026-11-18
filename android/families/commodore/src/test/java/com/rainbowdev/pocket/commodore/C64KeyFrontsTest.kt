package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.FrontMark
import com.rainbowdev.pocket.core.MarkLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The C64's key fronts: its graphics drawn from the character ROM, and the digit keys' words. */
class C64KeyFrontsTest {
    private val upper = TestRoms.keyboardIn(C64CharacterSet.UPPER_GRAPHICS).fronts
    private val lower = TestRoms.keyboardIn(C64CharacterSet.LOWER_UPPER).fronts

    private fun glyph(set: C64CharacterSet, petscii: Int) =
        MarkLook.Glyph(TestRoms.characters.glyph(set, Petscii.screenCode(petscii)!!).map { it.toInt() and 0xFF })

    @Test
    fun aLettersFrontIsCommodoresGraphicThenShifts() {
        val set = C64CharacterSet.UPPER_GRAPHICS
        assertEquals(
            listOf(FrontMark(glyph(set, 0xB0), setOf("CBM")), FrontMark(glyph(set, 0xC1), setOf("LSHIFT", "RSHIFT", "SHIFT_LOCK"))),
            upper["A"]!!.marks
        )
    }

    @Test
    fun inLowerCaseShiftTypesCapitalsSoOnlyCommodoresGraphicIsShown() {
        assertEquals(listOf(FrontMark(glyph(C64CharacterSet.LOWER_UPPER, 0xB0), setOf("CBM"))), lower["A"]!!.marks)
    }

    @Test
    fun aGraphicBothTypeIsPrintedOnce() {
        // ↑: SHIFT and C= both type π.
        assertEquals(listOf(setOf("CBM", "LSHIFT", "RSHIFT", "SHIFT_LOCK")), upper["^"]!!.marks.map { it.typedWith })
    }

    @Test
    fun theDigitsPrintTheirControlColoursAndReverse() {
        val words = "1234567890".map { digit -> upper[digit.toString()]!!.marks.single().look }
        assertEquals(
            listOf("BLK", "WHT", "RED", "CYN", "PUR", "GRN", "BLU", "YEL", "RVS ON", "RVS OFF").map(MarkLook::Word),
            words
        )
        assertEquals(setOf("CTRL"), upper["1"]!!.marks.single().typedWith)
    }

    @Test
    fun aKeyThatTypesNoGraphicHasNoFront() {
        assertNull(upper["RET"])
        assertNull("SHIFT SPACE is a blank graphic", upper["SPC"])
    }
}
