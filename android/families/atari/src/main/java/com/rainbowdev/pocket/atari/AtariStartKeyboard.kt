package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.libretro.CoreKeyboard
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.libretro.TypingTable

/**
 * An Atari start's keyboard. Its keys don't change with what runs (their
 * fronts are printed, [AtariFronts]), so it never shows a keyboard of its
 * own; and it types nothing for a paste yet: pasting ATASCII comes with
 * reading the Atari's screen (SHARED_MODULES_DESIGN.md 15.11, stage 3).
 */
internal object AtariStartKeyboard : CoreKeyboard {
    override val typing: TypingTable = TypingTable.of(emptyMap())

    override fun now(memory: CoreMemory): KeyboardNow? = null
}
