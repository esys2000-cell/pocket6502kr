package com.pocket6502.apple.core

import com.pocket6502.apple.disk.ProdosVolume
import java.io.File
import java.io.RandomAccessFile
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
        ProdosImage.read(fileName, channel, ::kindOf)
    }

    /** What the disk named [fileName] is, from its bytes [read] at any offset. */
    internal fun kindOf(fileName: String, read: (offset: Long, length: Int) -> ByteArray?): Kind =
        kindOf(ProdosImage.volumeOf(fileName, read))

    private fun kindOf(volume: ProdosVolume?): Kind {
        volume ?: return Kind.OTHER
        val top = volume.directory()
        if (!top.complete) return Kind.OTHER
        if (top.file("PRODOS") == null) {
            return if (volume.totalBlocks > FLOPPY_BLOCKS) Kind.NEEDS_SYSTEM_DISK else Kind.OTHER
        }
        val system = top.directory("SYSTEM") ?: return Kind.OTHER
        return if (volume.directory(system.keyBlock).file("START.GS.OS") != null) Kind.SYSTEM_DISK else Kind.OTHER
    }

    /** A disk that can't be read (gone, a broken archive) is [Kind.OTHER]. */
    private inline fun guard(block: () -> Kind): Kind = try {
        block()
    } catch (_: java.io.IOException) {
        Kind.OTHER
    }
}
