package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.CoreMemory

/**
 * An Atari's memory as patch 0007 maps it, for tests: the CPU's 64K ("")
 * and ANTIC's registers at $D400 ("IO"), set as a test needs.
 */
internal class AtariMemory : CoreMemory {
    val ram = ByteArray(0x10000)
    val antic = ByteArray(16)

    override fun read(space: String, address: Long, size: Int): ByteArray? = when (space) {
        "" -> ByteArray(size) { ram[((address + it) and 0xFFFF).toInt()] }
        "IO" -> if (address >= 0xD400 && address + size <= 0xD410) antic.copyOfRange((address - 0xD400).toInt(), (address - 0xD400).toInt() + size) else null
        else -> null
    }

    /** ANTIC showing [list] (at [at]) with DMA on, normal width, the ROM font. */
    fun showing(list: List<Int>, at: Int = 0x9C20, chbase: Int = 0xE0) {
        list.forEachIndexed { i, b -> ram[at + i] = b.toByte() }
        antic[0x0] = 0x22 // display list DMA, normal width
        antic[0x2] = (at and 0xFF).toByte()
        antic[0x3] = (at shr 8).toByte()
        antic[0x9] = chbase.toByte()
    }

    /** [text] at [address] as ANTIC's codes (ATASCII 32–95 are 0–63). */
    fun write(address: Int, text: String) = text.forEachIndexed { i, c ->
        ram[address + i] = (if (c in ' '..'_') c.code - 32 else c.code).toByte()
    }

    companion object {
        /** The OS's GRAPHICS 0 list: 24 blank lines, 24 text lines from [screen], wait for the frame. */
        fun graphics0(screen: Int, at: Int = 0x9C20) =
            listOf(0x70, 0x70, 0x70, 0x42, screen and 0xFF, screen shr 8) + List(23) { 0x02 } + listOf(0x41, at and 0xFF, at shr 8)
    }
}
