package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.libretro.CoreKeyboard
import com.rainbowdev.pocket.libretro.CoreMemory

/**
 * An Atari start's keyboard: ATASCII typed with the Atari's keys
 * ([AtariKeyTable.TYPING]), and the keyboard as the OS's caps lock has it
 * now (SHFLOK, read from the core's memory): what a letter key types, and
 * how a paste's letters type, and CAPS lit while it types capitals. Its
 * fronts are printed ([AtariFronts]).
 */
internal object AtariStartKeyboard : CoreKeyboard {
    override val typing = AtariKeyTable.TYPING

    private val CAPS_ON = KeyboardNow(AtariFronts.PRINTED, AtariPaste(capitals = true), LetterCase.CAPITALS, lit = setOf(AtariKeyboard.CAPS))
    private val CAPS_OFF = KeyboardNow(AtariFronts.PRINTED, AtariPaste(capitals = false), LetterCase.SMALL)

    /** Either of two keyboards, by the OS's caps lock: the same instance until it changes. Null when memory can't be read. */
    override fun now(memory: CoreMemory): KeyboardNow? {
        val shflok = memory.read(AtariDisplayList.RAM, SHFLOK, 1)?.let { it[0].toInt() and 0xFF } ?: return null
        // 0 small letters; $40 capitals; $80 CTRL's lock, whose letters are graphics: not small letters either.
        return if (shflok == SMALL_LETTERS) CAPS_OFF else CAPS_ON
    }

    /** The OS's note of the caps lock. */
    private const val SHFLOK = 0x2BEL
    private const val SMALL_LETTERS = 0
}
