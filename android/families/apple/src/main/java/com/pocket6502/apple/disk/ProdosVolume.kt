package com.pocket6502.apple.disk

/**
 * A ProDOS volume's directories, read a block at a time: [blocks] gives
 * block n's 512 bytes, or null past the end of the disk. Nothing else is
 * read, so a hard disk costs a few blocks, not the whole image. Used for
 * PROGRAMS ON DISK ([com.pocket6502.apple.core.DiskDirectory]) and the
 * IIgs System disk check ([com.pocket6502.apple.core.IigsSystemDisk]).
 */
class ProdosVolume private constructor(
    private val blocks: (Int) -> ByteArray?,
    /** The volume's size, from its header. */
    val totalBlocks: Int
) {

    /**
     * One directory entry; [keyBlock] is a subdirectory's first block,
     * [fileType] ProDOS's file type ($B3 a IIgs program, S16).
     */
    class Entry(val name: String, val storageType: Int, val keyBlock: Int, val fileType: Int = 0) {
        val isFile get() = storageType in 1..3
        val isDirectory get() = storageType == 0xD
    }

    /** A directory's entries in order, and whether its whole chain of blocks was read. */
    class Directory(val entries: List<Entry>, val complete: Boolean) {
        fun file(name: String): Entry? = entries.firstOrNull { it.isFile && it.name == name }
        fun directory(name: String): Entry? = entries.firstOrNull { it.isDirectory && it.name == name }
    }

    /** The directory whose first block is [key] (the top level by default). */
    fun directory(key: Int = ROOT): Directory {
        val out = mutableListOf<Entry>()
        val seen = HashSet<Int>()
        var b = key
        while (b != 0) {
            if (!seen.add(b) || seen.size > MAX_DIRECTORY_BLOCKS) return Directory(out, complete = false)
            val blk = block(b) ?: return Directory(out, complete = false)
            for (i in 0 until ENTRIES_PER_BLOCK) {
                val e = 4 + i * ENTRY_LENGTH
                val type = (blk[e].toInt() and 0xF0) shr 4
                val len = blk[e].toInt() and 0x0F
                // 0xE / 0xF: the directory's own header, not an entry.
                if (type == 0 || type >= 0xE || len == 0) continue
                out += Entry(
                    String(blk, e + 1, len, Charsets.US_ASCII), type, le16(blk, e + 0x11),
                    fileType = blk[e + 0x10].toInt() and 0xFF
                )
            }
            b = le16(blk, 2)
        }
        return Directory(out, complete = true)
    }

    private fun block(n: Int): ByteArray? = blocks(n)?.takeIf { it.size == BLOCK }

    companion object {
        const val BLOCK = 512
        /** The top directory's first block (the volume header). */
        const val ROOT = 2
        private const val ENTRIES_PER_BLOCK = 13
        private const val ENTRY_LENGTH = 39
        /** A broken chain can't loop forever. */
        private const val MAX_DIRECTORY_BLOCKS = 64

        /** The volume on the disk, or null when block 2 holds no ProDOS volume header. */
        fun open(blocks: (Int) -> ByteArray?): ProdosVolume? {
            val key = blocks(ROOT)?.takeIf { it.size == BLOCK } ?: return null
            if ((key[4].toInt() and 0xF0) != 0xF0 || (key[4].toInt() and 0x0F) == 0) return null
            return ProdosVolume(blocks, le16(key, 0x29))
        }

        internal fun le16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    }
}
