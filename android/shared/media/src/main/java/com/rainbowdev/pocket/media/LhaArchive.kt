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
 * Throws [IOException] for an archive it can't read. Read from a [File],
 * or from its bytes ([of]) when they're already in memory.
 */
class LhaArchive private constructor(private val source: Source) {
    constructor(file: File) : this(Source.InFile(file))

    /** Every file and folder in the archive, in its order. */
    val entries: List<LhaEntry> = damagedAsIOException { source.open().use(::readHeaders) }

    /** The entry at [path] (`/` between folders, any case), or null. */
    fun find(path: String): LhaEntry? = entries.firstOrNull { it.path.equals(path, ignoreCase = true) }

    /**
     * [entry]'s bytes, unpacked and checked against its CRC-16; [maxBytes]
     * the most it may be, so a broken header can't ask for gigabytes.
     */
    fun read(entry: LhaEntry, maxBytes: Long = Int.MAX_VALUE.toLong()): ByteArray = damagedAsIOException { unpack(entry, maxBytes) }

    private fun unpack(entry: LhaEntry, maxBytes: Long): ByteArray {
        if (entry.size > maxBytes) throw IOException("${entry.path} is ${entry.size} bytes, more than $maxBytes")
        val packed = ByteArray(entry.packedSize.toInt())
        source.open().use { it.seek(entry.dataOffset); it.readFully(packed) }
        val bytes = when (val method = entry.method) {
            LhaMethod.STORED -> packed
            LhaMethod.FOLDER -> ByteArray(0)
            else -> LhaDecoder(packed, method.windowBits, entry.size.toInt()).decode()
        }
        if (Crc16.of(bytes) != entry.crc) throw IOException("${entry.path} is damaged (CRC)")
        return bytes
    }

    /**
     * Runs [read], keeping the promise that an archive it can't read throws
     * [IOException]: damaged headers or packed bytes the checks above don't
     * catch end in an index or a size out of range instead.
     */
    private inline fun <T> damagedAsIOException(read: () -> T): T = try {
        read()
    } catch (e: IndexOutOfBoundsException) {
        throw IOException("the LHA archive is damaged", e)
    } catch (e: NegativeArraySizeException) {
        throw IOException("the LHA archive is damaged", e)
    } catch (e: IllegalArgumentException) {
        throw IOException("the LHA archive is damaged", e)
    }

    private fun readHeaders(input: Reader): List<LhaEntry> {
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
            if (entry.packedSize < 0 || entry.size < 0 || entry.dataOffset + entry.packedSize > input.length()) {
                throw IOException("LHA entry ${entry.path} runs past the archive's end")
            }
            entries += entry
            input.seek(entry.dataOffset + entry.packedSize)
        }
        return entries
    }

    /** Levels 0 and 1: a byte of header size, then the name; level 1 adds extended headers, counted in the packed size. */
    private fun readLevel01(input: Reader, start: Long, head: ByteArray, level: Int): LhaEntry {
        val headerSize = head.u8(0) + 2
        val rest = ByteArray(atLeast(headerSize - 21, LEVEL_01_REST, start)).also { input.readFully(it) }
        val nameLength = rest.u8(0)
        if (1 + nameLength + 2 > rest.size) throw IOException("LHA header at $start is damaged")
        val name = rest.copyOfRange(1, 1 + nameLength)
        val crc = rest.u16(1 + nameLength)
        var packed = head.u32(7)
        var folder = ByteArray(0)
        var fileName = name
        var dataOffset = start + headerSize
        if (level == 1) {
            var next = rest.u16(headerSize - 21 - 2)
            while (next > 0) {
                val ext = ByteArray(atLeast(next, EXT_HEADER, start)).also { input.readFully(it) }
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
    private fun readLevel2(input: Reader, start: Long, head: ByteArray): LhaEntry {
        val headerSize = head.u16(0)
        val rest = ByteArray(atLeast(headerSize - 21, LEVEL_2_REST, start)).also { input.readFully(it) }
        val crc = rest.u16(0)
        var at = 3 // after the CRC and the OS's id
        var next = rest.u16(at)
        at += 2
        var folder = ByteArray(0)
        var fileName = ByteArray(0)
        while (next > 0) {
            if (next < EXT_HEADER || at + next > rest.size) throw IOException("LHA header at $start is damaged")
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

    /** Where the archive's bytes are: a file, or memory. */
    private sealed interface Source {
        fun open(): Reader

        class InFile(val file: File) : Source {
            override fun open(): Reader = FileReader(RandomAccessFile(file, "r"))
        }

        class InMemory(val bytes: ByteArray) : Source {
            override fun open(): Reader = BytesReader(bytes)
        }
    }

    /** The archive read from a position: the little of a file [readHeaders] and [read] need. */
    private interface Reader : AutoCloseable {
        val filePointer: Long
        fun length(): Long
        fun seek(position: Long)
        /** The next byte, or -1 at the end. */
        fun read(): Int
        fun readFully(into: ByteArray, at: Int = 0, count: Int = into.size - at)
    }

    private class FileReader(private val file: RandomAccessFile) : Reader {
        override val filePointer: Long get() = file.filePointer
        override fun length() = file.length()
        override fun seek(position: Long) = file.seek(position)
        override fun read() = file.read()
        override fun readFully(into: ByteArray, at: Int, count: Int) = file.readFully(into, at, count)
        override fun close() = file.close()
    }

    private class BytesReader(private val bytes: ByteArray) : Reader {
        override var filePointer: Long = 0
        override fun length() = bytes.size.toLong()
        override fun seek(position: Long) { filePointer = position }
        override fun read(): Int = if (filePointer < bytes.size) bytes[filePointer++.toInt()].toInt() and 0xFF else -1
        override fun readFully(into: ByteArray, at: Int, count: Int) {
            if (filePointer + count > bytes.size) throw IOException("LHA archive ends early")
            bytes.copyInto(into, at, filePointer.toInt(), filePointer.toInt() + count)
            filePointer += count
        }
        override fun close() = Unit
    }

    companion object {
        /** The archive whose [bytes] are in memory. */
        fun of(bytes: ByteArray): LhaArchive = LhaArchive(Source.InMemory(bytes))

        private const val EXT_NAME = 0x01
        private const val EXT_FOLDER = 0x02
        /** The least a level 0 or 1 header holds after its first 21 bytes: a name's length and the CRC. */
        private const val LEVEL_01_REST = 3
        /** The least a level 2 header holds after its first 21 bytes: the CRC, the OS's id, the first extended header's size. */
        private const val LEVEL_2_REST = 5
        /** The least an extended header is: its type and the next one's size. */
        private const val EXT_HEADER = 3

        /** [size] as a header says it, when it's at least [least]; a damaged header otherwise. */
        private fun atLeast(size: Int, least: Int, start: Long): Int =
            if (size >= least) size else throw IOException("LHA header at $start is damaged")

        /** Folders are split by 0xFF in an extended header, by `\` in some level 0 names. */
        private fun pathOf(bytes: ByteArray): String =
            String(bytes, Charsets.ISO_8859_1).replace('ÿ', '/').replace('\\', '/')

        private fun ByteArray.u8(at: Int) = this[at].toInt() and 0xFF
        private fun ByteArray.u16(at: Int) = u8(at) or (u8(at + 1) shl 8)
        private fun ByteArray.u32(at: Int) = (u16(at).toLong()) or (u16(at + 2).toLong() shl 16)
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
