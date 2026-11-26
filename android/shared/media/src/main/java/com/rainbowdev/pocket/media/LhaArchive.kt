package com.rainbowdev.pocket.media

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/**
 * An LHA archive (`.lha`, `.lzh`): the format of most of a home computer's
 * archives once hard drives came. Its [entries] are read from their headers
 * alone, so listing a big archive reads only those; [read] unpacks one.
 *
 * Takes header levels 0, 1 and 2 and the methods [LhaMethod] names: stored,
 * and the LZSS-with-Huffman `-lh5-`, `-lh6-` and `-lh7-`, one algorithm with
 * a 8, 32 or 64 KB window. Each file's CRC-16 is checked as it's unpacked.
 * Throws [IOException] for an archive it can't read.
 */
class LhaArchive(private val file: File) {

    /** Every file and folder in the archive, in its order. */
    val entries: List<LhaEntry> = RandomAccessFile(file, "r").use(::readHeaders)

    /** The entry at [path] (`/` between folders, any case), or null. */
    fun find(path: String): LhaEntry? = entries.firstOrNull { it.path.equals(path, ignoreCase = true) }

    /**
     * [entry]'s bytes, unpacked and checked against its CRC-16; [maxBytes]
     * the most it may be, so a broken header can't ask for gigabytes.
     */
    fun read(entry: LhaEntry, maxBytes: Long = Int.MAX_VALUE.toLong()): ByteArray {
        if (entry.size > maxBytes) throw IOException("${entry.path} is ${entry.size} bytes, more than $maxBytes")
        val packed = ByteArray(entry.packedSize.toInt())
        RandomAccessFile(file, "r").use { it.seek(entry.dataOffset); it.readFully(packed) }
        val bytes = when (val method = entry.method) {
            LhaMethod.STORED -> packed
            LhaMethod.FOLDER -> ByteArray(0)
            else -> LhaDecoder(packed, method.windowBits, entry.size.toInt()).decode()
        }
        if (Crc16.of(bytes) != entry.crc) throw IOException("${entry.path} is damaged (CRC)")
        return bytes
    }

    private fun readHeaders(input: RandomAccessFile): List<LhaEntry> {
        val entries = mutableListOf<LhaEntry>()
        while (input.filePointer < input.length()) {
            val start = input.filePointer
            val first = input.read()
            if (first <= 0) break // the archive's end mark, or its end
            val head = ByteArray(21).also { it[0] = first.toByte(); input.readFully(it, 1, 20) }
            val level = head[20].toInt()
            val entry = when (level) {
                0, 1 -> readLevel01(input, start, head, level)
                2 -> readLevel2(input, start, head)
                else -> throw IOException("LHA header level $level at $start")
            }
            entries += entry
            input.seek(entry.dataOffset + entry.packedSize)
        }
        return entries
    }

    /** Levels 0 and 1: a byte of header size, then the name; level 1 adds extended headers, counted in the packed size. */
    private fun readLevel01(input: RandomAccessFile, start: Long, head: ByteArray, level: Int): LhaEntry {
        val headerSize = head.u8(0) + 2
        val rest = ByteArray(headerSize - 21).also(input::readFully)
        val nameLength = rest.u8(0)
        val name = rest.copyOfRange(1, 1 + nameLength)
        val crc = rest.u16(1 + nameLength)
        var packed = head.u32(7)
        var folder = ByteArray(0)
        var fileName = name
        var dataOffset = start + headerSize
        if (level == 1) {
            var next = rest.u16(headerSize - 21 - 2)
            while (next > 0) {
                val ext = ByteArray(next).also(input::readFully)
                when (ext.u8(0)) {
                    EXT_NAME -> fileName = ext.copyOfRange(1, next - 2)
                    EXT_FOLDER -> folder = ext.copyOfRange(1, next - 2)
                }
                packed -= next
                dataOffset += next
                next = ext.u16(next - 2)
            }
        }
        return entry(head, folder, fileName, packed, crc, dataOffset)
    }

    /** Level 2: a 16-bit header size covering its extended headers, the name in one of them. */
    private fun readLevel2(input: RandomAccessFile, start: Long, head: ByteArray): LhaEntry {
        val headerSize = head.u16(0)
        val rest = ByteArray(headerSize - 21).also(input::readFully)
        val crc = rest.u16(0)
        var at = 3 // after the CRC and the OS's id
        var next = rest.u16(at)
        at += 2
        var folder = ByteArray(0)
        var fileName = ByteArray(0)
        while (next > 0) {
            val ext = rest.copyOfRange(at, at + next)
            when (ext.u8(0)) {
                EXT_NAME -> fileName = ext.copyOfRange(1, next - 2)
                EXT_FOLDER -> folder = ext.copyOfRange(1, next - 2)
            }
            at += next
            next = ext.u16(next - 2)
        }
        return entry(head, folder, fileName, head.u32(7), crc, start + headerSize)
    }

    private fun entry(head: ByteArray, folder: ByteArray, name: ByteArray, packed: Long, crc: Int, dataOffset: Long): LhaEntry {
        val methodId = String(head, 2, 5, Charsets.ISO_8859_1)
        val method = LhaMethod.entries.firstOrNull { it.id == methodId } ?: throw IOException("LHA method $methodId isn't supported")
        val path = (pathOf(folder) + "/" + pathOf(name)).split('/').filter { it.isNotEmpty() }.joinToString("/")
        return LhaEntry(path, head.u32(11), packed, method, crc, dataOffset)
    }

    private companion object {
        const val EXT_NAME = 0x01
        const val EXT_FOLDER = 0x02

        /** Folders are split by 0xFF in an extended header, by `\` in some level 0 names. */
        fun pathOf(bytes: ByteArray): String =
            String(bytes, Charsets.ISO_8859_1).replace('ÿ', '/').replace('\\', '/')

        fun ByteArray.u8(at: Int) = this[at].toInt() and 0xFF
        fun ByteArray.u16(at: Int) = u8(at) or (u8(at + 1) shl 8)
        fun ByteArray.u32(at: Int) = (u16(at).toLong()) or (u16(at + 2).toLong() shl 16)
    }
}

/** One file or folder in an [LhaArchive]. */
data class LhaEntry(
    /** Its place in the archive, `/` between folders: `WHDLoad/C/WHDLoad`. */
    val path: String,
    /** Unpacked, in bytes. */
    val size: Long,
    internal val packedSize: Long,
    val method: LhaMethod,
    internal val crc: Int,
    internal val dataOffset: Long
) {
    val isFolder: Boolean get() = method == LhaMethod.FOLDER
    /** The last part of [path]. */
    val name: String get() = path.substringAfterLast('/')
}

/** How an [LhaEntry] is packed: its five-character id, and the LZSS window it uses. */
enum class LhaMethod(val id: String, internal val windowBits: Int) {
    STORED("-lh0-", 0),
    FOLDER("-lhd-", 0),
    LH5("-lh5-", 13),
    LH6("-lh6-", 15),
    LH7("-lh7-", 16)
}

/** The CRC-16 LHA keeps for each file (polynomial 0xA001, reflected, starting at 0). */
internal object Crc16 {
    private val TABLE = IntArray(256) { n ->
        (0 until 8).fold(n) { crc, _ -> if (crc and 1 != 0) (crc ushr 1) xor 0xA001 else crc ushr 1 }
    }

    fun of(bytes: ByteArray): Int = bytes.fold(0) { crc, b -> (crc ushr 8) xor TABLE[(crc xor b.toInt()) and 0xFF] }
}
