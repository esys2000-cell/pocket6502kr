package com.rainbowdev.pocket.core

/**
 * Packed game files: a wrapper around one disk, which decides the drive the
 * file goes in. A `.gz` holds the file it's named after ("Game.d64.gz" holds
 * "Game.d64"), one level only. An engine that can't run a packed disk
 * unpacks it itself.
 */
object Packing {
    const val GZ = "gz"
    const val ZIP = "zip"

    /** The packed formats, by extension. */
    val FORMATS = setOf(ZIP, GZ)

    fun isPacked(fileName: String): Boolean = fileExtension(fileName) in FORMATS

    /** A zip: its disk is known only by reading it ([DiskNames]). */
    fun isZip(fileName: String): Boolean = fileExtension(fileName) == ZIP

    /**
     * The disk [fileName] holds, as its name says: a `.gz`'s inner file, null
     * when that's packed too; any other file is its own.
     */
    fun diskName(fileName: String): String? {
        if (fileExtension(fileName) != GZ) return fileName
        return fileName.dropLast(GZ.length + 1).takeIf { !isPacked(it) }
    }
}
