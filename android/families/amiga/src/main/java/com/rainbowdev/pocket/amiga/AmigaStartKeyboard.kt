package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PasteEncoder
import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.core.PasteSwitch
import com.rainbowdev.pocket.core.PowerOnFronts
import com.rainbowdev.pocket.libretro.CoreKeyboard
import com.rainbowdev.pocket.libretro.CoreMemory

/**
 * An Amiga start's keyboard: ASCII typed with the A500's keys
 * ([AmigaKeyTable.TYPING]). Its keys show only what's on their tops (the
 * shifted characters among them), the same before a start and during one;
 * an unshifted letter types a small one.
 */
internal object AmigaStartKeyboard : CoreKeyboard, PowerOnFronts {
    override val typing = AmigaKeyTable.TYPING

    private val NOW = KeyboardNow(KeyFronts.NONE, AmigaPaste, LetterCase.SMALL)

    override fun now(memory: CoreMemory): KeyboardNow = NOW

    override fun read(model: MachineModel, romDirectory: String?): KeyFronts = KeyFronts.NONE
}

/**
 * Pasted text as the Amiga types it: each character its keys
 * ([AmigaKeyTable.CHARACTERS]), a new line RETURN; anything else isn't typed.
 */
internal object AmigaPaste : PasteEncoder {
    /** The Shell takes a line of up to 255 characters. */
    override val maxLineLength: Int get() = 255
    override val newline: Byte = AmigaKeyTable.NEWLINE.toByte()
    override val switch: PasteSwitch? get() = null

    override fun read(text: String, at: Int, switchOn: Boolean): PasteRead {
        val c = text.codePointAt(at)
        if (c > Char.MAX_VALUE.code || c.toChar() !in AmigaKeyTable.CHARACTERS) return PasteRead.Untypable(c)
        return PasteRead.Keys(listOf(c.toByte()), Character.charCount(c), c.toChar().toString())
    }
}
