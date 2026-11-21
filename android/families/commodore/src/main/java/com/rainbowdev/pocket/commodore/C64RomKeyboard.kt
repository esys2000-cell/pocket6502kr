package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.libretro.CoreKeyboard
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.libretro.KeyStroke
import com.rainbowdev.pocket.libretro.TypingTable
import java.io.File

/**
 * A C64 start's keyboard, made from the ROMs it starts with: how each
 * PETSCII code is typed (its KERNAL's tables), the keys' fronts as their
 * keycaps print them, and for each character set how a paste is read and
 * what an unshifted letter types. Which set is shown is the VIC-II's
 * ([C64Video]); the fronts are the same in both.
 */
internal class C64RomKeyboard private constructor(
    override val typing: TypingTable,
    private val bySet: Map<C64CharacterSet, KeyboardNow>
) : CoreKeyboard {

    override fun now(memory: CoreMemory): KeyboardNow? = C64Video.textMode(memory)?.let { bySet.getValue(it.set) }

    /** The keyboard as the C64 switches on, before a program changes the character set. */
    val atPowerOn: KeyboardNow get() = bySet.getValue(C64CharacterSet.AT_POWER_ON)

    companion object {
        /**
         * From the KERNAL and character ROM in [roms], a ROM folder. Throws
         * [java.io.IOException] if either can't be read, [IllegalArgumentException]
         * if either isn't one.
         */
        fun read(roms: File): C64RomKeyboard =
            of(File(roms, C64Roms.KERNAL.canonicalName).readBytes(), File(roms, C64Roms.CHARACTERS.canonicalName).readBytes())

        /** From the start's KERNAL and character ROM. Throws if either isn't one. */
        fun of(kernal: ByteArray, characters: ByteArray): C64RomKeyboard {
            val tables = KernalKeyTables.read(kernal)
            val glyphs = C64CharacterRom.read(characters)
            val typed = (0 until TypingTable.SIZE).mapNotNull { code -> tables.keyFor(code)?.let { code to stroke(it.first, it.second) } }.toMap()
            val printed = C64KeyFronts.printed(tables, glyphs)
            val bySet = C64CharacterSet.entries.associateWith { set ->
                KeyboardNow(
                    fronts = printed,
                    paste = C64Paste(set, typed.keys),
                    unshiftedLetters = if (set == C64CharacterSet.LOWER_UPPER) LetterCase.SMALL else LetterCase.CAPITALS
                )
            }
            return C64RomKeyboard(TypingTable.of(typed), bySet)
        }

        /** [key] pressed at [level], as the core's keymap has the keys. */
        private fun stroke(key: String, level: KeyLevel): KeyStroke {
            val pressed = checkNotNull(C64Keyboard.strokeFor(key)) { "the matrix's $key is one of the keyboard's keys" }
            val held = level.held?.let { checkNotNull(C64Keyboard.strokeFor(it)).key } ?: 0
            return KeyStroke(pressed.key, held)
        }
    }
}
