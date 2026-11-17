package com.pocket6502.check

import com.pocket6502.apple.core.IigsSystemDisk

/**
 * An 800 KB ProDOS disk with no `PRODOS`: a IIgs game that can't start by
 * itself and asks for the System disk ([IigsSystemDisk.Kind.NEEDS_SYSTEM_DISK]).
 */
object NeedsGsosGame {
    const val FILE_STEM = "pocketneedsgs"
    const val FILE_NAME = "$FILE_STEM.po"

    fun bytes(): ByteArray =
        ProdosCheckImage(blocks = DISK_35_BLOCKS, volume = "GAME", listOf(ProdosCheckImage.File("GAME"))).bytes()
}

/**
 * An 800 KB ProDOS disk with `PRODOS` and `SYSTEM/START.GS.OS`: what the
 * app takes as a IIgs System disk ([IigsSystemDisk.Kind.SYSTEM_DISK]). It
 * doesn't really start GS/OS; the checks only watch it go in D1.
 */
object CheckSystemDisk {
    /** No dashes or capitals: the file list shows the name as it is. */
    const val FILE_STEM = "pocketsyscheck"
    const val FILE_NAME = "$FILE_STEM.po"

    fun bytes(): ByteArray = ProdosCheckImage(
        blocks = DISK_35_BLOCKS,
        volume = "SYSTEM.DISK",
        listOf(
            ProdosCheckImage.File("PRODOS"),
            ProdosCheckImage.Folder("SYSTEM", listOf(ProdosCheckImage.File("START.GS.OS")))
        )
    ).bytes()
}

/** A 3.5" disk's blocks. */
private const val DISK_35_BLOCKS = 1600
