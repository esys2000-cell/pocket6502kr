package com.pocket6502.check

/**
 * A ProDOS disk image for the checks, built in memory: a volume of [blocks]
 * blocks named [volume] whose top directory holds [entries]. Only the
 * directories are real: a file is its directory entry, with no blocks of
 * its own, which is all the app reads to tell what a disk is.
 */
internal class ProdosCheckImage(
    private val blocks: Int,
    private val volume: String,
    private val entries: List<Entry>
) {
    sealed interface Entry {
        val name: String
    }

    /** A file of ProDOS file type [type]. */
    class File(override val name: String, val type: Int = 0) : Entry

    class Folder(override val name: String, val entries: List<Entry>) : Entry

    fun bytes(): ByteArray {
        val image = ByteArray(blocks * BLOCK_SIZE)
        image.entry(VOLUME_BLOCK, 0, STORAGE_VOLUME, volume)
        image[VOLUME_BLOCK * BLOCK_SIZE + 0x29] = (blocks and 0xFF).toByte()
        image[VOLUME_BLOCK * BLOCK_SIZE + 0x2A] = (blocks shr 8).toByte()
        var free = FIRST_FREE_BLOCK
        fun fill(block: Int, entries: List<Entry>) {
            // Entry 0 is the directory's own header; one block each is enough here.
            require(entries.size < ENTRIES_PER_BLOCK) { "more entries than one directory block holds" }
            entries.forEachIndexed { i, entry ->
                when (entry) {
                    is File -> image.entry(block, i + 1, STORAGE_SEEDLING, entry.name, type = entry.type)
                    is Folder -> {
                        val key = free++
                        image.entry(block, i + 1, STORAGE_SUBDIRECTORY, entry.name, key = key)
                        image.entry(key, 0, STORAGE_SUBDIRECTORY_HEADER, entry.name)
                        fill(key, entry.entries)
                    }
                }
            }
        }
        fill(VOLUME_BLOCK, entries)
        return image
    }

    /** Entry [index] of the directory block [block]: its storage type and name length, name, file type and key block. */
    private fun ByteArray.entry(block: Int, index: Int, storage: Int, name: String, type: Int = 0, key: Int = 0) {
        val at = block * BLOCK_SIZE + 4 + index * ENTRY_SIZE
        this[at] = ((storage shl 4) or name.length).toByte()
        name.forEachIndexed { i, c -> this[at + 1 + i] = c.code.toByte() }
        this[at + 0x10] = type.toByte()
        this[at + 0x11] = (key and 0xFF).toByte()
        this[at + 0x12] = (key shr 8).toByte()
    }

    private companion object {
        const val BLOCK_SIZE = 512
        /** The volume directory's first block, as ProDOS lays it out. */
        const val VOLUME_BLOCK = 2
        /** The first block after the volume directory's four. */
        const val FIRST_FREE_BLOCK = 6
        const val ENTRY_SIZE = 39
        const val ENTRIES_PER_BLOCK = 13
        const val STORAGE_SEEDLING = 0x1
        const val STORAGE_SUBDIRECTORY = 0xD
        const val STORAGE_SUBDIRECTORY_HEADER = 0xE
        const val STORAGE_VOLUME = 0xF
    }
}
