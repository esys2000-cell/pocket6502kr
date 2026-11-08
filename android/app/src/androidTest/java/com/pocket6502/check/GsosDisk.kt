package com.pocket6502.check

import com.pocket6502.core.IigsDisk

/**
 * A 140 KB ProDOS disk whose one file is a IIgs program (file type S16):
 * a IIgs disk the catalog can't know, told apart only by what's on it
 * ([IigsDisk.hasIigsFiles]), not by its size. It doesn't start; it's
 * only for the library to look at.
 */
object GsosDisk {
    /** No dashes or capitals: the card's title is the file name as it is. */
    const val FILE_STEM = "pocketgscheck"
    const val FILE_NAME = "$FILE_STEM.po"

    private const val BLOCKS = 280
    private const val BLOCK_SIZE = 512
    /** The volume directory's first block, as ProDOS lays it out. */
    private const val VOLUME_BLOCK = 2
    private const val ENTRY_SIZE = 39
    private const val STORAGE_VOLUME = 0xF
    private const val STORAGE_SEEDLING = 0x1

    fun bytes(): ByteArray {
        val image = ByteArray(BLOCKS * BLOCK_SIZE)
        val volume = VOLUME_BLOCK * BLOCK_SIZE
        image.entry(volume, 0, STORAGE_VOLUME, "CHECK")
        image[volume + 0x29] = (BLOCKS and 0xFF).toByte()
        image[volume + 0x2A] = (BLOCKS shr 8).toByte()
        image.entry(volume, 1, STORAGE_SEEDLING, "GAME", IigsDisk.TYPE_S16)
        return image
    }

    /** Directory entry [index] of the block at [block]: its storage type and name length, name and file type. */
    private fun ByteArray.entry(block: Int, index: Int, storage: Int, name: String, type: Int = 0) {
        val at = block + 4 + index * ENTRY_SIZE
        this[at] = ((storage shl 4) or name.length).toByte()
        name.forEachIndexed { i, c -> this[at + 1 + i] = c.code.toByte() }
        this[at + 0x10] = type.toByte()
    }
}
