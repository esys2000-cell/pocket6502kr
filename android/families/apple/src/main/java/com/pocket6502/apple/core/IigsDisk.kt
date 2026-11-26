package com.pocket6502.apple.core

import com.pocket6502.apple.disk.ProdosVolume
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.library.Certainty
import com.rainbowdev.pocket.library.Claim
import com.rainbowdev.pocket.library.MediaFile

/**
 * Which Apple a disk is for, the II / IIe or the IIgs (MEDIA_RECOGNITION_DESIGN.md
 * MR-d, amended 2026-11-25; decided first 2026-11-05). Every Apple takes
 * every Apple disk, so each is recognised, but opened only when its size
 * can't say:
 *
 * - A 5.25" disk is the II's by its size ([NIB_BYTES] for a `.nib`): of the
 *   machines here, the II / IIe is the one that runs 5.25" software. Never
 *   opened, so a big folder's first UPDATE opens none of them.
 * - A 3.5" disk is the IIgs's by its size: AppleWin's Disk II takes 5.25"
 *   disks only.
 * - A hard disk, or a packed one (whose size says nothing), is read: the
 *   IIgs's when it has files only a IIgs runs ([hasIigsFiles]): an S16
 *   program (ProDOS type $B3) at the top or in `SYSTEM/`, or GS/OS itself
 *   (`SYSTEM/START.GS.OS`). So an Apple II hard disk such as Total Replay
 *   stays on the II / IIe.
 *
 * The catalog wins over all of it, and MACHINE on a card's page over the
 * catalog ([com.rainbowdev.pocket.library.GameGrouper]).
 */
object IigsDisk {

    /** ProDOS file type of a GS/OS program (S16). */
    const val TYPE_S16 = 0xB3

    /** A 5.25" `.nib`: 35 tracks of 6,656 nibbles ([DiskImageDecoder]). */
    const val NIB_BYTES = 35L * 6_656

    /** Images whose size says what they are: not a `.hdv` (a hard disk at any size), nor a packed or `.nib` one. */
    private val SIZED_EXTENSIONS = AppleFormats.SECTORS + AppleFormats.TWO_IMG + "woz"

    /** Which Apple [file] is for, and how sure that is. */
    fun claim(file: MediaFile): Claim {
        val size = file.size
        val extension = fileExtension(file.disk)
        if (extension == "nib") {
            // A .nib is 5.25" only; one of another size may be another machine's (a C64 nibbler dump).
            return Claim(AppleModel.APPLE_II_GROUP, if (size == NIB_BYTES) Certainty.BY_SHAPE else Certainty.BY_EXTENSION)
        }
        if (size > 0 && extension in SIZED_EXTENSIONS) {
            when (KegsDiskPlacement.slotFor(size)) {
                KegsDiskPlacement.SLOT_525 -> return Claim(AppleModel.APPLE_II_GROUP, Certainty.BY_SHAPE)
                KegsDiskPlacement.SLOT_35 -> return Claim(AppleModel.IIGS_GROUP, Certainty.BY_SHAPE)
            }
        }
        // A hard disk, or a packed disk: its files say.
        val volume = ProdosImage.volumeOf(file.disk, file::read)
            ?: return Claim(AppleModel.APPLE_II_GROUP, Certainty.BY_EXTENSION)
        return if (hasIigsFiles(volume)) Claim(AppleModel.IIGS_GROUP, Certainty.BY_SIGNATURE)
        else Claim(AppleModel.APPLE_II_GROUP, Certainty.BY_SHAPE)
    }

    /** True when the disk named [fileName], its bytes [read] at any offset, has IIgs-only files. Only directory blocks are read. */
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
