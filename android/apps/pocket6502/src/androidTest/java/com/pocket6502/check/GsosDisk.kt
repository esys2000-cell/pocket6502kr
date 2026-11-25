package com.pocket6502.check

import com.pocket6502.apple.core.IigsDisk

/**
 * A 2 MB ProDOS hard disk whose one file is a IIgs program (file type S16):
 * a IIgs disk the catalog can't know, told apart only by what's on it
 * ([IigsDisk.claim]): a hard disk's size says nothing (a 5.25" disk's says
 * the II's, and isn't read: MEDIA_RECOGNITION_DESIGN.md MR-d). It doesn't
 * start; it's only for the library to look at.
 */
object GsosDisk {
    /** No dashes or capitals: the card's title is the file name as it is. */
    const val FILE_STEM = "pocketgscheck"
    const val FILE_NAME = "$FILE_STEM.po"

    fun bytes(): ByteArray =
        ProdosCheckImage(blocks = 4_096, volume = "CHECK", listOf(ProdosCheckImage.File("GAME", IigsDisk.TYPE_S16))).bytes()
}
