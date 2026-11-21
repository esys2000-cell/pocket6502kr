package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.FrontMark
import com.rainbowdev.pocket.core.KeyFront
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.MarkLook

/**
 * The C64's key fronts, as its keycaps print them: C='s graphic on the left
 * and SHIFT's on the right, each drawn from the character ROM's upper case
 * and graphics set, where the KERNAL types a graphic; and the digit keys'
 * words for what CTRL types: the colours on 1–8, RVS ON and RVS OFF on 9
 * and 0. A graphic both type (π on ↑) is printed once.
 *
 * Printed, so they never change: in lower and upper case SHIFT types the
 * capitals, and the keys still show SHIFT's graphics, as a real C64's do
 * (the screen says which set is on; decided with the user, 2026-11-21).
 */
internal object C64KeyFronts {
    /** The words the digit keys print, by the code CTRL types. */
    private val WORDS = mapOf(
        0x90 to "BLK", 0x05 to "WHT", 0x1C to "RED", 0x9F to "CYN",
        0x9C to "PUR", 0x1E to "GRN", 0x1F to "BLU", 0x9E to "YEL",
        Petscii.REVERSE_ON to "RVS ON", Petscii.REVERSE_OFF to "RVS OFF"
    )
    private const val DIGITS = "1234567890"
    /** The set whose graphics the keycaps print: the one the C64 switches on in. */
    private val PRINTED = C64CharacterSet.UPPER_GRAPHICS

    fun printed(tables: KernalKeyTables, characters: C64CharacterRom): KeyFronts {
        val fronts = C64KeyMatrix.KEYS.associateWith { key ->
            val marks = listOfNotNull(graphic(tables, characters, key, KeyLevel.CBM), graphic(tables, characters, key, KeyLevel.SHIFT)) +
                listOfNotNull(word(tables, key))
            KeyFront(marks.groupBy { it.look }.map { (look, same) -> FrontMark(look, same.flatMap { it.typedWith }.toSet()) })
        }
        return KeyFronts(fronts.filterValues { it.marks.isNotEmpty() })
    }

    /** The glyph [key] types at [level] in the [PRINTED] set, when it's a graphic there with pixels to print. */
    private fun graphic(tables: KernalKeyTables, characters: C64CharacterRom, key: String, level: KeyLevel): FrontMark? {
        val screen = tables.typed(key, level)?.let(Petscii::screenCode) ?: return null
        if (PRINTED.character(screen) != null) return null
        val rows = characters.glyph(PRINTED, screen).map { it.toInt() and 0xFF }
        if (rows.all { it == 0 }) return null
        return FrontMark(MarkLook.Glyph(rows), level.modifiers)
    }

    private fun word(tables: KernalKeyTables, key: String): FrontMark? {
        if (key !in DIGITS.map(Char::toString)) return null
        val word = tables.typed(key, KeyLevel.CTRL)?.let(WORDS::get) ?: return null
        return FrontMark(MarkLook.Word(word), KeyLevel.CTRL.modifiers)
    }
}
