package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.media.DiskUnpack
import java.io.File
import java.io.IOException

/**
 * The file a core is given for a packed disk ([LibretroMachine.coreFile]):
 * a `.zip`'s or a `.gz`'s disk unpacked, and read-only, so the [machine]
 * sees it write-protected. A core that opens a packed disk itself writes a
 * save into a copy of its own that's thrown away (VICE answers a SAVE to a
 * `.d64.gz` with 00, OK, and the `.gz` never changes), so the app unpacks
 * it and says so; any other file goes as it is.
 */
class PackedDisks(private val machine: MachineTerms) {
    /** Why a packed disk stays write-protected, whatever WRITE PROTECT says. */
    val staysProtected: String =
        "This disk is packed (.zip or .gz). The ${machine.machine} runs it from a temporary unpacked copy, so changes can't be " +
            "saved back to it and write-protection stays ON.\nTo save games on it, unpack it and put the unpacked disk in the drive."

    /**
     * The file for [path] in [drive], unpacked into [folder] (the engine's
     * own) when it's a zip or a gz. Throws [IOException] when there's no
     * disk of [drive]'s in it, or it can't be made read-only.
     */
    fun coreFile(path: String, drive: MediaSlot, folder: File): CoreFile {
        if (!Packing.isZip(path) && fileExtension(path) != Packing.GZ) return CoreFile(path)
        val disk = DiskUnpack(drive.formats).unpack(File(path), drive.maxBytes, folder)
        if (!disk.setReadOnly()) throw IOException("Can't write-protect ${disk.name}")
        return CoreFile(disk.path, staysProtected = staysProtected)
    }
}
