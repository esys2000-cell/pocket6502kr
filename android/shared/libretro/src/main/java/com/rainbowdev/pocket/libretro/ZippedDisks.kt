package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.media.DiskUnpack
import java.io.File
import java.io.IOException

/**
 * The file a core that opens no zips is given for a disk
 * ([LibretroMachine.coreFile]): a zip's disk unpacked, and read-only, so
 * the [machine] sees it write-protected, as its writes would never reach
 * the zip; any other file as it is.
 */
class ZippedDisks(private val machine: MachineTerms) {
    /** Why a zip's disk stays write-protected, whatever WRITE PROTECT says. */
    val staysProtected: String =
        "This disk is zipped. The ${machine.machine} runs it from a temporary unzipped copy, so changes can't be " +
            "saved back to the zip and write-protection stays ON.\nTo save games on it, unzip it and put the unzipped disk in the drive."

    /**
     * The file for [path] in [drive], unpacked into [folder] (the engine's
     * own) when it's a zip. Throws [IOException] when there's no disk of
     * [drive]'s in it, or it can't be made read-only.
     */
    fun coreFile(path: String, drive: MediaSlot, folder: File): CoreFile {
        if (!Packing.isZip(path)) return CoreFile(path)
        val disk = DiskUnpack(drive.formats).unpack(File(path), drive.maxBytes, folder)
        if (!disk.setReadOnly()) throw IOException("Can't write-protect ${disk.name}")
        return CoreFile(disk.path, staysProtected = staysProtected)
    }
}
