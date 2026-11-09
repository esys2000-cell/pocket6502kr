package com.rainbowdev.pocket.media

import java.io.OutputStream

/**
 * A writable folder of the user's disks, as seen by EXPORT DISKS. Android's
 * version is [DocumentDiskFolder]; tests use an in-memory one. Any call may
 * throw [SecurityException] if the folder's permission has gone.
 */
interface DiskFolder {
    /** The folder or file called [name] directly inside this one, or null. */
    fun find(name: String): DiskFolderEntry?
    fun createFolder(name: String): DiskFolder?
    fun createFile(name: String): DiskFolderFile?
}

sealed interface DiskFolderEntry {
    class Folder(val folder: DiskFolder) : DiskFolderEntry
    class File(val file: DiskFolderFile) : DiskFolderEntry
}

interface DiskFolderFile {
    /** Replaces the file's contents. */
    fun openTruncating(): OutputStream
    fun delete()
}

/** Opening the user's disk folder (see [DiskFolder]). */
sealed interface DiskFolderAccess {
    class Ready(val folder: DiskFolder) : DiskFolderAccess
    /** No disk folder has been chosen. */
    data object NotChosen : DiskFolderAccess
    /** Chosen, but gone or no longer writable. */
    data object Unreachable : DiskFolderAccess
}

/** Where a save state keeps its copy of the disk with [hash]. */
fun interface DiskSnapshots {
    fun file(hash: String): java.io.File
}
