package com.pocket6502.apple.core

/** Small ProDOS disk images for tests, built in memory. */
object ProdosTestImages {
    /**
     * A ProDOS disk of [blocks] blocks whose top directory holds [files]
     * (and SYSTEM/START.GS.OS when [gsos]).
     */
    fun prodos(blocks: Int, files: List<String>, gsos: Boolean = false): ByteArray {
        val d = ByteArray(blocks * 512)
        fun entry(block: Int, index: Int, type: Int, name: String, key: Int = 0) {
            val e = block * 512 + 4 + index * 39
            d[e] = ((type shl 4) or name.length).toByte()
            name.forEachIndexed { i, c -> d[e + 1 + i] = c.code.toByte() }
            d[e + 0x11] = (key and 0xFF).toByte(); d[e + 0x12] = (key shr 8).toByte()
        }
        // Block 2: the volume header (entry 0), then files.
        entry(2, 0, 0xF, "VOL")
        d[2 * 512 + 0x29] = (blocks and 0xFF).toByte(); d[2 * 512 + 0x2A] = (blocks shr 8).toByte()
        files.forEachIndexed { i, name -> entry(2, i + 1, 1, name) }
        if (gsos) {
            entry(2, files.size + 1, 0xD, "SYSTEM", key = 6)
            entry(6, 0, 0xE, "SYSTEM")
            entry(6, 1, 2, "START.GS.OS")
        }
        return d
    }

    /** A 3.5" game that can't start without the System disk (no PRODOS). */
    fun needsSystemDisk(): ByteArray = prodos(1600, listOf("GAME"))

    /** A GS/OS System disk. */
    fun systemDisk(): ByteArray = prodos(1600, listOf("PRODOS"), gsos = true)
}
