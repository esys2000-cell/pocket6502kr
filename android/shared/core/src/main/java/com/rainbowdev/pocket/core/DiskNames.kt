package com.rainbowdev.pocket.core

/**
 * The disk each of a folder's game files holds, which decides the drive it
 * goes in and the family it's for. A zip's disk is known only by reading
 * the zip, so it's [zips]' (zip name → the disk inside, as the library read
 * it); any other file is named after its disk ([Packing.diskName]).
 */
class DiskNames(private val zips: Map<String, String>) {

    /** The disk [fileName] holds; null for a zip not read, or a file that names no disk. */
    fun of(fileName: String): String? = if (Packing.isZip(fileName)) zips[fileName] else Packing.diskName(fileName)

    companion object {
        /** No zip read: only files named after their disk are known. */
        val BY_NAME = DiskNames(emptyMap())
    }
}
