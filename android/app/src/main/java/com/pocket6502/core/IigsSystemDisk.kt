package com.pocket6502.core

import com.pocket6502.disk.ProdosVolume
import com.pocket6502.disk.TwoImgHeader
import java.io.File
import java.io.FilterInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel

/**
 * What the IIgs System disk feature reads off a disk (IIGS_DESIGN.md
 * section 7). Many IIgs games are data disks for GS/OS: a ProDOS disk
 * starts by loading the file `PRODOS` from its top level, so a 3.5" or
 * hard disk without one can't start itself. 5.25" disks and disks that
 * aren't ProDOS are never "in need": they start as they always have.
 * Only directory blocks are read; a `.zip` / `.gz` is unpacked in memory.
 */
object IigsSystemDisk {

    /** The System disk the user chose: the file's document uri, name, and place in the disk folder. */
    data class Ref(val uri: String, val name: String, val folderPath: String?)

    /** What a disk is, for the IIgs start. */
    enum class Kind {
        /** Starts GS/OS (`PRODOS` and `SYSTEM/START.GS.OS`): can be the System disk. */
        SYSTEM_DISK,
        /** A ProDOS 3.5" or hard disk without `PRODOS`: needs the System disk to start. */
        NEEDS_SYSTEM_DISK,
        /** Anything else: starts by itself (or doesn't) as before. */
        OTHER
    }

    /** A 5.25" disk's blocks: those start themselves from slot 6. */
    private const val FLOPPY_BLOCKS = 280

    /** What the disk in [file] is; a disk that can't be read is [Kind.OTHER]. */
    fun kindOf(file: File): Kind = guard {
        RandomAccessFile(file, "r").channel.use { kindOf(file.name, it) }
    }

    /**
     * What the disk named [fileName] is, read through [channel] (a file the
     * user picked, opened by the caller, who closes it). Only directory
     * blocks are read; a packed disk is unpacked in memory.
     */
    fun kindOf(fileName: String, channel: FileChannel): Kind = guard {
        if (KegsDiskUnpack.isPacked(fileName)) {
            // From the start each time (a zip is read twice); the caller closes the channel.
            val (inner, bytes) = KegsDiskUnpack.read(fileName) {
                object : FilterInputStream(Channels.newInputStream(channel.position(0))) {
                    override fun close() {}
                }
            }
            kindOf(inner, bytesReader(bytes))
        } else {
            kindOf(fileName, channelReader(channel))
        }
    }

    /** What the disk named [fileName] is, from its bytes [read] at any offset. */
    internal fun kindOf(fileName: String, read: (offset: Long, length: Int) -> ByteArray?): Kind {
        val volume = volumeOf(fileName, read) ?: return Kind.OTHER
        val top = volume.directory()
        if (!top.complete) return Kind.OTHER
        if (top.file("PRODOS") == null) {
            return if (volume.totalBlocks > FLOPPY_BLOCKS) Kind.NEEDS_SYSTEM_DISK else Kind.OTHER
        }
        val system = top.directory("SYSTEM") ?: return Kind.OTHER
        return if (volume.directory(system.keyBlock).file("START.GS.OS") != null) Kind.SYSTEM_DISK else Kind.OTHER
    }

    /**
     * The ProDOS volume in the image, or null. A `.2mg` says where its
     * blocks are; `.po` / `.hdv` are blocks; so is a `.dsk` / `.do` bigger
     * than a 5.25" disk (a 5.25" one is never moved, so its sector order
     * doesn't matter here).
     */
    private fun volumeOf(fileName: String, read: (Long, Int) -> ByteArray?): ProdosVolume? {
        val (start, length) = when (fileName.substringAfterLast('.', "").lowercase()) {
            "2mg", "2img" -> {
                val header = read(0, TwoImgHeader.SIZE)?.let(TwoImgHeader::parse) ?: return null
                if (!header.prodosOrder) return null
                header.offset.toLong() to header.length.toLong()
            }
            "po", "hdv", "dsk", "do" -> 0L to Long.MAX_VALUE     // to the end of the file
            else -> return null
        }
        return ProdosVolume.open { n ->
            val o = n.toLong() * ProdosVolume.BLOCK
            if (n < 0 || o + ProdosVolume.BLOCK > length) null else read(start + o, ProdosVolume.BLOCK)
        }
    }

    private fun bytesReader(data: ByteArray): (Long, Int) -> ByteArray? = { offset, length ->
        if (offset < 0 || offset + length > data.size) null
        else data.copyOfRange(offset.toInt(), offset.toInt() + length)
    }

    private fun channelReader(channel: FileChannel): (Long, Int) -> ByteArray? = read@{ offset, length ->
        if (offset < 0 || offset + length > channel.size()) return@read null
        val buffer = ByteBuffer.allocate(length)
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, offset + buffer.position()) < 0) return@read null
        }
        buffer.array()
    }

    /** A disk that can't be read (gone, a broken archive) is [Kind.OTHER]. */
    private inline fun guard(block: () -> Kind): Kind = try {
        block()
    } catch (_: java.io.IOException) {
        Kind.OTHER
    }
}
