package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.input.PasteText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pasted text as the C64 types it: petcat's codes, the letters as each character set has them, Unicode PETSCII. */
class C64PasteTest {
    private val upper = C64CharacterSet.UPPER_GRAPHICS
    private val lower = C64CharacterSet.LOWER_UPPER

    private fun codes(text: String, set: C64CharacterSet = upper, switchOn: Boolean = false): List<Int> =
        PasteText.prepare(text, switchOn, TestRoms.keyboardIn(set).paste).keys.map { it.toInt() and 0xFF }

    @Test
    fun aListingsCodesAreTheirPetscii() {
        assertEquals(listOf(0x93, 0x05, 0x12, 0x92, 0x11, 0x85), codes("{clr}{wht}{rvon}{rvof}{down}{f1}"))
    }

    @Test
    fun codesAreReadInAnyCaseAndByTheOtherToolsNames() {
        assertEquals(codes("{clr}"), codes("{CLR}"))
        assertEquals(codes("{clr}"), codes("{clear}"))
        assertEquals(codes("{rvon}"), codes("{RVS ON}"))
    }

    @Test
    fun aCodeRepeatsWithACountBeforeOrAfter() {
        assertEquals(List(3) { 0x11 }, codes("{3 down}"))
        assertEquals(List(3) { 0x11 }, codes("{3down}"))
        assertEquals(List(10) { 0x20 }, codes("{space*10}"))
    }

    @Test
    fun aCodeMayBeANumber() {
        assertEquals(listOf(0x93, 0x93), codes("{147}{\$93}"))
    }

    @Test
    fun theKeysCodesAreTheGraphicsTheyType() {
        assertEquals(listOf(0xB0, 0xC1, 0xA0, 0xA8), codes("{CBM-A}{SHIFT-A}{SHIFT-SPACE}{CBM-POUND}"))
    }

    @Test
    fun anUnknownCodeIsLeftOutAndNamedOnce() {
        val p = PasteText.prepare("A{bogus}B{bogus}{999}", false, TestRoms.keyboardIn(upper).paste)
        assertEquals(listOf(0x41, 0x42), p.keys.map { it.toInt() })
        assertEquals(listOf("{bogus}", "{999}"), p.unknownCodes)
    }

    @Test
    fun aCodeNoKeyTypesIsUnknown() {
        // $FF is π's copy, which no key types ({SHIFT-^} is $DE); nor does any key type $80.
        assertEquals(listOf("{\$ff}", "{\$80}"), PasteText.prepare("{\$ff}{\$80}", false, TestRoms.keyboardIn(upper).paste).unknownCodes)
    }

    @Test
    fun aBraceWithoutItsCloseIsJustABrace() {
        val read = TestRoms.keyboardIn(upper).paste.read("{clr", 0, switchOn = false)
        assertTrue("the C64 has no { to type", read is PasteRead.Untypable)
    }

    @Test
    fun inUpperCaseBothCasesTypeTheLetters() {
        assertEquals(codes("PRINT"), codes("print"))
        assertEquals(listOf(0x50, 0x52), codes("PR"))
    }

    @Test
    fun capitalsAreShiftedReadsCapitalsAsPetcatWritesThem() {
        assertEquals("small: the letters; capitals: their graphics", listOf(0x41, 0xC1), codes("aA", switchOn = true))
    }

    @Test
    fun inLowerCaseACapitalTypesWithShift() {
        assertEquals(listOf(0x41, 0xC1), codes("aA", lower))
        assertNull("the switch is upper case's only", TestRoms.keyboardIn(lower).paste.switch)
    }

    @Test
    fun petcatsAsciiForPoundUpArrowAndLeftArrow() {
        assertEquals(listOf(0x5C, 0x5E, 0x5F), codes("\\^_"))
        assertEquals(codes("\\^_"), codes("£↑←"))
    }

    @Test
    fun unicodePetsciiIsTheCodeInTheSetShown() {
        assertEquals("π, ♥, ♠", listOf(0xDE, 0xD3, 0xC1), codes("π♥♠"))
        assertEquals("▒ is C= + in both sets", codes("▒"), codes("▒", lower))
        assertEquals("✓ is lower case's only", emptyList<Int>(), codes("✓"))
        assertEquals("✓ is SHIFT @ in lower case (\$FA is its copy)", listOf(0xBA), codes("✓", lower))
    }

    @Test
    fun aSymbolForLegacyComputingIsOneCharacterOfTwoChars() {
        // U+1FB8C LEFT HALF MEDIUM SHADE, C= -.
        val p = PasteText.prepare("\uD83E\uDF8C", false, TestRoms.keyboardIn(upper).paste)
        assertEquals(listOf(0xDC), p.keys.map { it.toInt() and 0xFF })
        assertEquals(0, p.droppedCount)
    }

    @Test
    fun anEmojiTheC64HasntGotIsOneCharacterLeftOut() {
        val p = PasteText.prepare("A\uD83D\uDE00B", false, TestRoms.keyboardIn(upper).paste)
        assertEquals(listOf(0x41, 0x42), p.keys.map { it.toInt() and 0xFF })
        assertEquals(1, p.droppedCount)
    }

    @Test
    fun thePreviewShowsTheCodesAsWrittenAndTheRestAsTheC64DrawsThem() {
        val p = PasteText.prepare("10 print\"{clr}♥\"", false, TestRoms.keyboardIn(upper).paste)
        assertEquals(listOf("10 PRINT\"{clr}♥\""), p.previewLines)
    }

    @Test
    fun aLineEndsWithReturn() {
        assertEquals(listOf(0x41, 0x0D, 0x42, 0x0D), codes("A\nB\n"))
    }
}
