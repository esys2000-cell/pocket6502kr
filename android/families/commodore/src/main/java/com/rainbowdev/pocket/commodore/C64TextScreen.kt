package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.TextGrid
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.libretro.CoreTextScreen

/**
 * The C64's text screen, where the VIC-II reads it ([C64Video]). Only text
 * drawn with the character ROM is read, as only it says which letter a
 * code is: a bitmap screen, a blanked one, or a game's own font has none.
 * A graphic reads as a space.
 */
object C64TextScreen : CoreTextScreen {
    private const val COLUMNS = 40
    private const val ROWS = 25
    private const val RAM = ""

    override fun read(memory: CoreMemory, area: ScreenArea): TextGrid? {
        val mode = C64Video.textMode(memory) ?: return null
        val codes = memory.read(RAM, mode.screen.toLong(), COLUMNS * ROWS) ?: return null
        val rows = (0 until ROWS).map { row ->
            buildString {
                for (column in 0 until COLUMNS) {
                    append(mode.set.character(codes[row * COLUMNS + column].toInt(), mode.extendedColour) ?: ' ')
                }
            }
        }
        return TextGrid(COLUMNS, ROWS, firstRow = 0, rows, area)
    }
}
