package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.CoreMemory

/**
 * Where ANTIC draws text: its display list followed, scanline by scanline,
 * from its registers in the core's memory (tools/patches/atari800-libretro/
 * 0007 lists them as "IO", the CPU's 64K as ""). Only a screen ANTIC draws
 * in standard 40-column text, mode 2, as the OS and BASIC do, is read, and
 * only one whose text lines come together as one block: the whole screen,
 * or the window under a mixed-mode picture.
 */
internal object AtariDisplayList {
    /** The text lines ANTIC draws now; null when it draws none it can be read as, or the list can't be followed. */
    fun textBlock(memory: CoreMemory): TextBlock? {
        val antic = memory.read(IO, ANTIC, ANTIC_REGISTERS) ?: return null
        val dmactl = antic[DMACTL].toInt() and 0xFF
        if (dmactl and DISPLAY_LIST_DMA == 0 || dmactl and WIDTH != NORMAL_WIDTH) return null
        val chbase = antic[CHBASE].toInt() and 0xFF
        if (chbase !in ROM_FONTS) return null
        var at = word(antic[DLISTL], antic[DLISTH])
        var scanline = 0
        var scan = -1
        val lines = mutableListOf<TextLine>()
        repeat(MAX_INSTRUCTIONS) {
            if (scanline >= AtariMachine.FRAME.height) return block(lines)
            val instruction = byte(memory, at) ?: return null
            val mode = instruction and 0x0F
            when {
                mode == BLANK -> { scanline += (instruction shr 4 and 7) + 1; at = next(at, 1) }
                mode == JUMP -> {
                    if (instruction and JUMP_AND_WAIT != 0) return block(lines)
                    at = word(memory, next(at, 1)) ?: return null
                }
                else -> {
                    // Fine scrolling moves what's fetched and shown: not read.
                    if (instruction and (HSCROL or VSCROL) != 0) return null
                    if (instruction and LOAD_MEMORY_SCAN != 0) scan = word(memory, next(at, 1)) ?: return null
                    if (scan < 0) return null
                    if (mode == TEXT) lines += TextLine(scanline, scan)
                    scanline += LINE_HEIGHT[mode]
                    scan = scanned(scan, LINE_BYTES[mode])
                    at = next(at, if (instruction and LOAD_MEMORY_SCAN != 0) 3 else 1)
                }
            }
        }
        return null
    }

    /** [lines] as one block, each just under the last; null when they're none, or in more than one. */
    private fun block(lines: List<TextLine>): TextBlock? {
        if (lines.isEmpty()) return null
        if (lines.zipWithNext().any { (above, below) -> below.scanline != above.scanline + TEXT_HEIGHT }) return null
        return TextBlock(lines.first().scanline, lines.map { it.address })
    }

    private fun byte(memory: CoreMemory, address: Int): Int? = memory.read(RAM, address.toLong(), 1)?.let { it[0].toInt() and 0xFF }
    private fun word(memory: CoreMemory, address: Int): Int? {
        val bytes = memory.read(RAM, address.toLong(), 2) ?: return null
        return word(bytes[0], bytes[1])
    }
    private fun word(low: Byte, high: Byte) = (low.toInt() and 0xFF) or (high.toInt() and 0xFF shl 8)

    /** ANTIC's display list counter, [bytes] on: it counts within a 1K block. */
    private fun next(at: Int, bytes: Int) = (at and 0xFC00) or ((at + bytes) and 0x03FF)

    /** ANTIC's screen counter, [bytes] on: it counts within a 4K block. */
    private fun scanned(scan: Int, bytes: Int) = (scan and 0xF000) or ((scan + bytes) and 0x0FFF)

    /** A text line ANTIC draws at [scanline] from the 40 bytes at [address]. */
    private class TextLine(val scanline: Int, val address: Int)

    /** Text lines one under another from [topScanline], each's 40 bytes at its address in [rows]. */
    class TextBlock(val topScanline: Int, val rows: List<Int>)

    const val RAM = ""
    private const val IO = "IO"
    private const val ANTIC = 0xD400L
    private const val ANTIC_REGISTERS = 16
    // ANTIC's registers, from $D400.
    private const val DMACTL = 0x0
    private const val DLISTL = 0x2
    private const val DLISTH = 0x3
    private const val CHBASE = 0x9
    private const val DISPLAY_LIST_DMA = 0x20
    private const val WIDTH = 0x03
    private const val NORMAL_WIDTH = 0x02
    /** The OS ROM's fonts: the standard one at $E000, and the XL's international one at $CC00. */
    private val ROM_FONTS = setOf(0xE0, 0xCC)

    /** Followed no further: a list that never jumps back doesn't hang the read. */
    private const val MAX_INSTRUCTIONS = 256
    // Display list instructions: the mode in the low four bits.
    private const val BLANK = 0
    private const val JUMP = 1
    private const val TEXT = 2
    const val TEXT_HEIGHT = 8
    private const val JUMP_AND_WAIT = 0x40
    private const val LOAD_MEMORY_SCAN = 0x40
    private const val VSCROL = 0x20
    private const val HSCROL = 0x10
    /** Each mode's line: its scanlines, and its bytes at normal width (modes 0 and 1 aren't lines). */
    private val LINE_HEIGHT = intArrayOf(0, 0, 8, 10, 8, 16, 8, 16, 8, 4, 4, 2, 1, 2, 1, 1)
    private val LINE_BYTES = intArrayOf(0, 0, 40, 40, 40, 40, 20, 20, 10, 10, 20, 20, 20, 40, 40, 40)
}
