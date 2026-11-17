package com.pocket6502.check

import com.pocket6502.apple.core.IigsDisk

/**
 * A 140 KB ProDOS disk whose one file is a IIgs program (file type S16):
 * a IIgs disk the catalog can't know, told apart only by what's on it
 * ([IigsDisk.hasIigsFiles]), not by its size. It doesn't start; it's
 * only for the library to look at.
 */
object GsosDisk {
    /** No dashes or capitals: the card's title is the file name as it is. */
    const val FILE_STEM = "pocketgscheck"
    const val FILE_NAME = "$FILE_STEM.po"

    fun bytes(): ByteArray =
        ProdosCheckImage(blocks = 280, volume = "CHECK", listOf(ProdosCheckImage.File("GAME", IigsDisk.TYPE_S16))).bytes()
}
