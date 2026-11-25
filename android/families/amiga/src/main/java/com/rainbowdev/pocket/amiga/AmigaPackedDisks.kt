package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.libretro.CoreFile
import com.rainbowdev.pocket.libretro.PackedDisks
import java.io.File

/**
 * The file PUAE is given for a disk ([AmigaMachine.coreFile]), and whether
 * it stays write-protected. An `.adf` as it is: WRITE PROTECT is the
 * user's. An `.adz` or a `.dms` as it is too, but always write-protected:
 * PUAE opens it so (UAE's rule for a compressed disk, `openwritefile`), the
 * Amiga told 28 when it writes, so WRITE PROTECT stays ON and says why. A
 * zip or a gzipped `.adf` goes in unpacked and read-only, as on the other
 * machines ([PackedDisks]): PUAE would unzip a zip to a folder of its own,
 * where a save would be lost.
 */
internal object AmigaPackedDisks {
    /** The Amiga's own packed floppies, which PUAE opens write-protected. */
    val PACKED = setOf("adz", "dms")

    private val SHARED = PackedDisks(AmigaModel.TERMS)

    /** Why a packed floppy stays write-protected, whatever WRITE PROTECT says. */
    val staysProtected: String =
        "This disk is packed (.adz or .dms). The Amiga can't save into a packed disk, so write-protection stays ON.\n" +
            "To save games on it, use the disk as an .adf."

    /** The file for [path] in [drive]; a zip's or a gz's disk unpacked into [folder] (the engine's own). Throws [java.io.IOException] when it can't be. */
    fun coreFile(path: String, drive: MediaSlot, folder: File): CoreFile = when (fileExtension(path)) {
        in PACKED -> CoreFile(path, staysProtected = staysProtected)
        else -> SHARED.coreFile(path, drive, folder)
    }
}
