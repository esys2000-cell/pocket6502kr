package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.TextGrid
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.libretro.CoreTextScreen

/**
 * The Atari's text, where ANTIC draws it ([AtariDisplayList]): standard
 * 40-column lines in the ROM's font, placed in the picture exactly where
 * they are. A graphic, and a character no word has, reads as a space.
 */
object AtariTextScreen : CoreTextScreen {
    private const val COLUMNS = 40

    override fun read(memory: CoreMemory, area: ScreenArea): TextGrid? {
        val block = AtariDisplayList.textBlock(memory) ?: return null
        val rows = block.rows.map { address ->
            val codes = memory.read(AtariDisplayList.RAM, address.toLong(), COLUMNS) ?: return null
            buildString { codes.forEach { append(character(it.toInt() and 0x7F)) } }
        }
        val frame = AtariMachine.FRAME
        val margin = (frame.width - PLAYFIELD_WIDTH) / 2f
        val within = ScreenArea(
            margin / frame.width,
            block.topScanline.toFloat() / frame.height,
            (frame.width - margin) / frame.width,
            (block.topScanline + rows.size * AtariDisplayList.TEXT_HEIGHT).toFloat() / frame.height
        )
        return TextGrid(COLUMNS, rows.size, firstRow = 0, rows, within.inside(area))
    }

    /** One of ANTIC's character codes (inverse taken off) as text: 0–63 are ATASCII 32–95; small letters as they are. */
    private fun character(code: Int): Char = when (code) {
        in 0..63 -> (code + 32).toChar()
        in 'a'.code..'z'.code -> code.toChar()
        '|'.code -> '|'
        else -> ' '
    }

    /** This area, as fractions of [frame]: where it is in the whole picture. */
    private fun ScreenArea.inside(frame: ScreenArea) = ScreenArea(
        frame.left + left * (frame.right - frame.left),
        frame.top + top * (frame.bottom - frame.top),
        frame.left + right * (frame.right - frame.left),
        frame.top + bottom * (frame.bottom - frame.top)
    )

    /** A normal-width playfield's pixels across, in the middle of the frame. */
    private const val PLAYFIELD_WIDTH = 320
}
