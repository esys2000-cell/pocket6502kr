package com.pocket6502.apple.core

import com.pocket6502.apple.disk.ProdosVolume
import com.rainbowdev.pocket.core.fileExtension
import java.nio.channels.FileChannel

/**
 * Is a disk the catalog doesn't know a IIgs game? (decided 2026-11-05)
 *
 * - A 3.5" disk by its size ([isThreeAndAHalf]): of the machines here
 *   only the IIgs reads one; AppleWin's Disk II takes 5.25" disks.
 * - Any other disk (a hard disk, a 5.25" disk, a packed one) when it has
 *   files only a IIgs runs ([hasIigsFiles]): an S16 program (ProDOS type
 *   $B3) at the top or in `SYSTEM/`, or GS/OS itself (`SYSTEM/START.GS.OS`).
 *   So an Apple II hard disk such as Total Replay stays on the II / IIe.
 *
 * The catalog wins over both ([com.rainbowdev.pocket.library.GameGrouper]).
 */
object IigsDisk {

    /** ProDOS file type of a GS/OS program (S16). */
    const val TYPE_S16 = 0xB3

    /** Images whose size says what they are: not a `.hdv` (a hard disk at any size), nor a packed or `.nib` (5.25" only) one. */
    private val SIZED_EXTENSIONS = AppleFormats.SECTORS + AppleFormats.TWO_IMG + "woz"

    /**
     * True for a 3.5" disk, from its name and size alone: an unpacked image
     * between a 5.25" disk and a hard disk ([KegsDiskPlacement.slotFor]).
     * A `.hdv` is a hard disk at any size; a `.zip` / `.gz`'s size says nothing.
     */
    fun isThreeAndAHalf(fileName: String, sizeBytes: Long): Boolean =
        sizeBytes > 0 &&
            fileExtension(fileName) in SIZED_EXTENSIONS &&
            KegsDiskPlacement.slotFor(sizeBytes) == KegsDiskPlacement.SLOT_35

    /**
     * True when the disk named [fileName], read through [channel] (opened
     * and closed by the caller), has IIgs-only files. Only directory blocks
     * are read; a disk that can't be read is false.
     */
    fun hasIigsFiles(fileName: String, channel: FileChannel): Boolean = try {
        ProdosImage.read(fileName, channel, ::hasIigsFiles)
    } catch (_: java.io.IOException) {
        false
    }

    /** [hasIigsFiles] of the disk named [fileName], from its bytes [read] at any offset. */
    internal fun hasIigsFiles(fileName: String, read: (offset: Long, length: Int) -> ByteArray?): Boolean =
        hasIigsFiles(ProdosImage.volumeOf(fileName, read))

    private fun hasIigsFiles(volume: ProdosVolume?): Boolean {
        volume ?: return false
        val top = volume.directory()
        if (top.entries.any { it.isFile && it.fileType == TYPE_S16 }) return true
        val system = top.directory("SYSTEM") ?: return false
        val inSystem = volume.directory(system.keyBlock)
        return inSystem.file("START.GS.OS") != null ||
            inSystem.entries.any { it.isFile && it.fileType == TYPE_S16 }
    }
}
