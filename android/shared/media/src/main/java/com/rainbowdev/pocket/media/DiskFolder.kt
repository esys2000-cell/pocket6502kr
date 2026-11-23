package com.rainbowdev.pocket.media

import java.io.OutputStream

/**
 * The user's disk folder (SET FOLDER) and everything in it, by document id:
 * what the library lists, EXPORT FILES and downloads write, and the file
 * list renames and deletes. Ids come from the storage and mean nothing on
 * their own: a rename may give a folder, and everything in it, new ones.
 * Android's version is [DocumentDiskFolder]; tests use an in-memory one.
 *
 * A call the storage refuses, or one made after the folder's permission
 * has gone, gives null or false. Only [openTruncating] and its stream
 * throw: [java.io.IOException], or [SecurityException] once the permission
 * has gone. Blocking: call off the main thread.
 */
interface DiskFolder {

    /** The disk folder itself, as the storage knows it: what the library's keys start with. */
    val treeUri: String

    /** The disk folder's own document id. */
    val rootId: String

    /** What's directly inside the folder [folderId], or null if it can't be read. */
    fun list(folderId: String): List<DiskDocument>?

    /** When the folder [folderId] last changed, or 0 if the storage doesn't say. */
    fun lastModified(folderId: String): Long

    /** A new folder [name] in [parentId]: its id, or null. */
    fun createFolder(parentId: String, name: String): String?

    /** A new, empty file [name] in [parentId]: its id, or null. */
    fun createFile(parentId: String, name: String): String?

    /** Writes the file [documentId] from the start, dropping what was there. */
    fun openTruncating(documentId: String): OutputStream

    /** Renames [documentId] to [name]: its id afterwards, or null. */
    fun rename(documentId: String, name: String): String?

    /** Deletes [documentId]; a folder goes with everything in it. */
    fun delete(documentId: String): Boolean

    /** True if [documentId] is somewhere inside the folder [folderId]. */
    fun isInside(documentId: String, folderId: String): Boolean

    /** The URI drives and saves keep for [documentId]. */
    fun uri(documentId: String): String

    /** The document id in [uri], if it's one of the storage's documents. */
    fun documentIdOf(uri: String): String?
}

/** A file or folder directly inside a folder of a [DiskFolder]. */
data class DiskDocument(
    val name: String,
    val documentId: String,
    /** What drives and saves keep for it ([DiskFolder.uri]). */
    val uri: String,
    val isDirectory: Boolean,
    /** In bytes; 0 when the storage doesn't say. */
    val size: Long,
    /** 0 when the storage doesn't say. */
    val lastModified: Long,
    /** The storage lets it be renamed / deleted. */
    val canRename: Boolean,
    val canDelete: Boolean
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
}

/** The file or folder called [name] directly inside [folderId], or null. */
fun DiskFolder.child(folderId: String, name: String): DiskDocument? = list(folderId)?.firstOrNull { it.name == name }

/** The folder at [path] (folder names) below [fromId], or null when part of it isn't there. */
fun DiskFolder.folderAt(path: List<String>, fromId: String = rootId): String? =
    path.fold(fromId as String?) { id, name ->
        id?.let { child(it, name) }?.takeIf { it.isDirectory }?.documentId
    }

/**
 * A folder of [disks]: its document id, and its [path] from the disk
 * folder (folder names; empty for the disk folder itself).
 */
data class DiskPlace(val disks: DiskFolder, val documentId: String, val path: List<String>) {

    /** Its subfolder [name], whose id is [documentId]. */
    fun inside(name: String, documentId: String) = DiskPlace(disks, documentId, path + name)

    /** It's inside the top folder, so ".." goes up from it. */
    val hasParent: Boolean get() = path.isNotEmpty()

    companion object {
        /** The top of [disks]. */
        fun root(disks: DiskFolder) = DiskPlace(disks, disks.rootId, emptyList())
    }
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
