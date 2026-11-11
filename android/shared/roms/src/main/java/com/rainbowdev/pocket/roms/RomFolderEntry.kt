package com.rainbowdev.pocket.roms

/** A file or folder in the user's ROM folder, as [RomCatalog.findIn] reads it. */
interface RomFolderEntry<E : RomFolderEntry<E>> {
    val name: String?
    val isFile: Boolean

    /** A folder's entries; null when it can't be read. */
    fun entries(): List<E>?
}

/** What [RomCatalog.findIn] found, by canonical name; not [complete] when a subfolder couldn't be read. */
data class RomSearch<E>(val found: Map<String, E>, val complete: Boolean)
