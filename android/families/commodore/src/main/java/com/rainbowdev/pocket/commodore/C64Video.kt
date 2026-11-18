package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.CoreMemory

/**
 * What the VIC-II shows, read from its registers and CIA 2's port A in
 * the core's memory (tools/patches/vice-libretro lists both chips'
 * registers as "IO"): a text screen in one of the character ROM's sets, or
 * nothing [textMode] can name.
 */
internal object C64Video {
    private const val IO = "IO"
    private const val VIC_CONTROL = 0xD011L
    private const val CIA2_PORT_A = 0xDD00L
    private const val BANK_SIZE = 0x4000
    private const val SCREEN_SIZE = 0x400
    private const val CHARACTERS_SIZE = 0x800

    /**
     * The text screen the VIC-II shows now: 40 × 25 screen codes at
     * [TextMode.screen], drawn with the character ROM's [TextMode.set].
     * Null when it shows something else: a bitmap, a blanked screen, a
     * game's own font, or a mode with no characters.
     */
    fun textMode(memory: CoreMemory): TextMode? {
        // $D011 to $D018: control 1, ..., control 2 at +5, memory pointers at +7.
        val vic = memory.read(IO, VIC_CONTROL, 8) ?: return null
        val cia2 = memory.read(IO, CIA2_PORT_A, 3) ?: return null
        val control = vic[0].toInt()
        val bitmap = control and 0x20 != 0
        val extendedColour = control and 0x40 != 0
        val multicolour = vic[5].toInt() and 0x10 != 0
        val displayOn = control and 0x10 != 0
        if (bitmap || !displayOn || (extendedColour && multicolour)) return null

        val pointers = vic[7].toInt() and 0xFF
        // The port's lines read high where they're inputs (DDRA, at +2), and pick bank 3 − their value.
        val bank = 3 - ((cia2[0].toInt() or cia2[2].toInt().inv()) and 3)
        // Only banks 0 and 2 see the character ROM.
        if (bank % 2 == 1) return null
        val characters = ((pointers shr 1) and 7) * CHARACTERS_SIZE
        val set = C64CharacterSet.entries.firstOrNull { it.vicAddress == characters } ?: return null
        return TextMode(set, screen = bank * BANK_SIZE + (pointers shr 4) * SCREEN_SIZE, extendedColour)
    }

    /** A text screen as the VIC-II draws it. */
    data class TextMode(
        val set: C64CharacterSet,
        /** Where its screen codes are in RAM. */
        val screen: Int,
        /** The top two bits of each code pick its background. */
        val extendedColour: Boolean
    )
}
