package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.libretro.CoreFile
import com.rainbowdev.pocket.libretro.ZippedDisks
import java.io.File

/**
 * The file PUAE is given for a disk ([AmigaMachine.coreFile]), and whether
 * it stays write-protected. An `.adf` as it is: WRITE PROTECT is the
 * user's. A packed `.adz`, `.dms` or gzipped `.adf` as it is too, but
 * always write-protected: PUAE opens it so (UAE's rule for a compressed
 * disk, `openwritefile`), the Amiga told 28 when it writes, so WRITE
 * PROTECT stays ON and says why. A zip PUAE would unzip to a folder of its
 * own, where a save would be lost, so it goes in unpacked and read-only
 * ([ZippedDisks]), as on the C64.
 */
internal object AmigaPackedDisks {
    /** Packed floppies PUAE opens itself, write-protected (a `.gz` is a gzipped `.adf`, as an `.adz` is). */
    val PACKED = setOf("adz", "dms", "gz")

    private val ZIPPED = ZippedDisks(AmigaModel.TERMS)

    /** Why a packed floppy stays write-protected, whatever WRITE PROTECT says. */
    val staysProtected: String =
        "This disk is packed (.adz, .dms or .gz). The Amiga can't save into a packed disk, so write-protection stays ON.\n" +
            "To save games on it, use the disk as an .adf."

    /** The file for [path] in [drive]; a zip's disk unpacked into [folder] (the engine's own). Throws [java.io.IOException] when it can't be. */
    fun coreFile(path: String, drive: MediaSlot, folder: File): CoreFile = when (fileExtension(path)) {
        in PACKED -> CoreFile(path, staysProtected = staysProtected)
        else -> ZIPPED.coreFile(path, drive, folder)
    }
}
