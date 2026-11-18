package com.rainbowdev.pocket.commodore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The KERNAL's keyboard tables, read from the user's KERNAL: what each key types with each modifier. */
class KernalKeyTablesTest {
    private val tables = TestRoms.kernal

    @Test
    fun everyCharacterKeyTypesWhatTheMatrixNamesItUnshifted() {
        // The matrix is wiring no ROM says: this is its check against the KERNAL.
        // A character key's action is its PETSCII code: ↑ is ^ ($5E), ← is _ ($5F), £ is \ ($5C).
        // (The cursor keys' actions, → and ↓, are arrows, checked with the named keys.)
        C64KeyMatrix.KEYS.filter { it.length == 1 && it[0].code < 0x80 }.forEach { key ->
            assertEquals(key, key[0].code, tables.typed(key, KeyLevel.NONE))
        }
    }

    @Test
    fun theNamedKeysTypeTheirControlCodes() {
        val expected = mapOf(
            "DEL" to 0x14, "RET" to 0x0D, "→" to 0x1D, "↓" to 0x11, "CLR_HOME" to 0x13, "RUN_STOP" to 0x03,
            "F1" to 0x85, "F3" to 0x86, "F5" to 0x87, "F7" to 0x88, "SPC" to 0x20
        )
        expected.forEach { (key, code) -> assertEquals(key, code, tables.typed(key, KeyLevel.NONE)) }
    }

    @Test
    fun shiftTypesTheOtherHalfOfEachKey() {
        assertEquals("SHIFT A: its graphic, \$C1", 0xC1, tables.typed("A", KeyLevel.SHIFT))
        assertEquals("SHIFT 1: !", '!'.code, tables.typed("1", KeyLevel.SHIFT))
        assertEquals("SHIFT CLR/HOME: CLR", 0x93, tables.typed("CLR_HOME", KeyLevel.SHIFT))
        assertEquals("SHIFT DEL: INST", 0x94, tables.typed("DEL", KeyLevel.SHIFT))
        assertEquals("SHIFT ↑: π", 0xDE, tables.typed("^", KeyLevel.SHIFT))
        assertEquals("SHIFT F1: F2", 0x89, tables.typed("F1", KeyLevel.SHIFT))
    }

    @Test
    fun commodoreTypesTheLeftGraphicAndTheSecondColours() {
        assertEquals("C= A", 0xB0, tables.typed("A", KeyLevel.CBM))
        assertEquals("C= 1: orange", 0x81, tables.typed("1", KeyLevel.CBM))
        assertEquals("C= 8: grey 3", 0x9B, tables.typed("8", KeyLevel.CBM))
    }

    @Test
    fun controlTypesTheColoursAndReverse() {
        val colours = listOf(0x90, 0x05, 0x1C, 0x9F, 0x9C, 0x1E, 0x1F, 0x9E)
        colours.forEachIndexed { i, code -> assertEquals("CTRL ${i + 1}", code, tables.typed("${i + 1}", KeyLevel.CTRL)) }
        assertEquals("CTRL 9: RVS ON", 0x12, tables.typed("9", KeyLevel.CTRL))
        assertEquals("CTRL 0: RVS OFF", 0x92, tables.typed("0", KeyLevel.CTRL))
        assertNull("CTRL F1 types nothing", tables.typed("F1", KeyLevel.CTRL))
    }

    @Test
    fun theModifiersTypeNothing() {
        C64KeyMatrix.MODIFIERS.forEach { key ->
            KeyLevel.entries.forEach { level -> assertNull("$key at $level", tables.typed(key, level)) }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun aFileThatIsntAKernalIsRefused() {
        KernalKeyTables.read(ByteArray(0x2000) { 0xFF.toByte() })
    }
}
