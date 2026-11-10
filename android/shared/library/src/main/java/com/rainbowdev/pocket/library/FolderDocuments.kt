package com.rainbowdev.pocket.library

/**
 * The disk folder's documents, by document id, as [DiskFolderEditor] needs
 * them: listing a folder, renaming and deleting. Ids come from the storage
 * and mean nothing on their own: a rename may give the folder, and
 * everything in it, new ones. Blocking: call off the main thread.
 */
interface FolderDocuments {

    /** A file or folder directly inside a folder. */
    data class Child(val name: String, val documentId: String, val isDirectory: Boolean)

    /** What's directly inside the folder [folderId], or null if it can't be read. */
    fun list(folderId: String): List<Child>?

    /** When the folder [folderId] last changed, or 0 if the storage doesn't say. */
    fun lastModified(folderId: String): Long

    /** Renames [documentId] to [name]: its id afterwards, or null if the storage refused. */
    fun rename(documentId: String, name: String): String?

    /** Deletes [documentId]; a folder goes with everything in it. False if the storage refused. */
    fun delete(documentId: String): Boolean

    /** True if [documentId] is somewhere inside the folder [folderId]. */
    fun isInside(documentId: String, folderId: String): Boolean
}

/** A drive's disk, by its document id: a rename or delete mustn't take its file away. */
data class DiskInUse(val drive: String, val fileName: String, val documentId: String)
