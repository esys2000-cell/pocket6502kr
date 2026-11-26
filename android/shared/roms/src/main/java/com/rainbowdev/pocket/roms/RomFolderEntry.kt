package com.rainbowdev.pocket.roms

/** A file or folder in the user's ROM folder, as [RomCatalog.findIn] reads it. */
interface RomFolderEntry<E : RomFolderEntry<E>> {
    val name: String?
    val isFile: Boolean
    /** A file's bytes; 0 for a folder. */
    val size: Long

    /** A file's SHA-256 in lower-case hex ([RomCatalog.sha256]); null when it can't be read. */
    fun sha256(): String?

    /** Copies a file into [target], at most [maxBytes] of it; false when it can't be read or is bigger. */
    fun copyTo(target: java.io.File, maxBytes: Long): Boolean

    /** A folder's entries; null when it can't be read. */
    fun entries(): List<E>?
}

/** What [RomCatalog.findIn] found, by canonical name; not [complete] when a subfolder or a file couldn't be read. */
data class RomSearch<E>(val found: Map<String, E>, val complete: Boolean)
