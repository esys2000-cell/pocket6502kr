package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.library.FolderDocuments.Child
import kotlinx.coroutines.sync.withLock

/**
 * RENAME and DELETE in the plain list, for the disk folder [treeUri]: a
 * folder is renamed, files and folders are deleted ([documents]), and what
 * the library keeps for each folder ([store]: its cards' listing, edits and
 * pictures) follows. A renamed folder's, and every built folder's inside it,
 * moves to its new key; a deleted folder's goes. [cardIds] gives a folder's
 * card ids, which its pictures are filed under.
 *
 * Nothing is done to the file of a disk in a drive ([DiskInUse]): the drive
 * writes the game's changes back to it.
 *
 * Each call returns what to tell the user when something wasn't done, or
 * null when everything was. Blocking: call off the main thread.
 */
class DiskFolderEditor(
    private val documents: FolderDocuments,
    private val store: LibraryStore,
    private val treeUri: String,
    private val cardIds: suspend (LibraryStore.Snapshot, LibraryEdits) -> Collection<String>
) {

    /** The folder the list shows: its document id and path from the disk folder. */
    data class Place(val documentId: String, val path: List<String>)

    /** Renames [folder], in [place], to [newName] (trimmed). */
    suspend fun rename(folder: Child, newName: String, place: Place, inUse: List<DiskInUse>): String? {
        val name = newName.trim()
        if (name == folder.name) return null
        val others = documents.list(place.documentId)?.filter { it.documentId != folder.documentId }
            ?: return "Can't read this folder"
        FolderName.problem(name, others.map { it.name })?.let { return it }
        holding(listOf(folder), inUse)?.let { return it }
        val before = documents.lastModified(place.documentId)
        val newId = documents.rename(folder.documentId, name) ?: return "Couldn't rename ${folder.name}"
        val listed = documents.list(place.documentId)
        // The storage may change the name it's given (a character it won't keep).
        val given = listed?.firstOrNull { it.documentId == newId }?.name ?: name
        store.writes.withLock {
            carryOver(place.path + folder.name, place.path + given, newId)
            if (listed != null) relist(place, listed, before)
        }
        return null
    }

    /** Deletes [items], in [place]; a folder goes with everything in it. */
    suspend fun delete(items: List<Child>, place: Place, inUse: List<DiskInUse>): String? {
        if (items.isEmpty()) return null
        holding(items, inUse)?.let { return it }
        val before = documents.lastModified(place.documentId)
        val failed = items.filterNot { documents.delete(it.documentId) }
        val listed = documents.list(place.documentId)
        store.writes.withLock {
            for (folder in items.filter { it.isDirectory && it !in failed }) {
                for (kept in store.snapshotsUnder(treeUri, place.path + folder.name)) {
                    store.forgetFolder(kept.folderKey, cardIds(kept.snapshot, store.edits(kept.folderKey)))
                }
            }
            if (listed != null) relist(place, listed, before)
        }
        return when (failed.size) {
            0 -> null
            1 -> "Couldn't delete ${failed[0].name}"
            else -> "Couldn't delete ${failed.size} of them"
        }
    }

    /** Why [items] can't be renamed or deleted: one is, or holds, a drive's disk. */
    private fun holding(items: List<Child>, inUse: List<DiskInUse>): String? {
        for (disk in inUse) for (item in items) {
            if (disk.documentId == item.documentId) {
                return "${disk.fileName} is in ${disk.drive}. Eject it first."
            }
            if (item.isDirectory && documents.isInside(disk.documentId, item.documentId)) {
                return "${item.name} holds ${disk.fileName}, which is in ${disk.drive}. Eject it first."
            }
        }
        return null
    }

    /**
     * Moves the records of every built folder at [from] or inside it to
     * where it is now, under [to] (the renamed folder, [renamedId]). One no
     * longer found there is forgotten.
     */
    private suspend fun carryOver(from: List<String>, to: List<String>, renamedId: String) {
        for (kept in store.snapshotsUnder(treeUri, from)) {
            val below = kept.snapshot.path.drop(from.size)
            val ids = cardIds(kept.snapshot, store.edits(kept.folderKey))
            val id = find(renamedId, below)
            val listed = id?.let(documents::list)
            if (id == null || listed == null) {
                store.forgetFolder(kept.folderKey, ids)
                continue
            }
            val moved = kept.snapshot.relisted(listed).copy(path = to + below)
            store.moveFolder(kept.folderKey, GameLibrary.Folder.keyOf(treeUri, id), moved, ids)
        }
    }

    /** The folder at [path] below the folder [startId], or null when it's not there. */
    private fun find(startId: String, path: List<String>): String? =
        path.fold(startId as String?) { id, name ->
            id?.let(documents::list)?.firstOrNull { it.isDirectory && it.name == name }?.documentId
        }

    /**
     * [place]'s saved listing after the change, from [listed]. Its cards
     * were up to date if its last-changed time was [before]'s: then they
     * still are, and it takes the new time, so no UPDATE is offered for
     * the change made here.
     */
    private fun relist(place: Place, listed: List<Child>, before: Long) {
        val key = GameLibrary.Folder.keyOf(treeUri, place.documentId)
        val snapshot = store.snapshot(key) ?: return
        val upToDate = snapshot.folderModified != 0L && snapshot.folderModified == before
        val relisted = snapshot.relisted(listed)
        store.saveSnapshot(
            key,
            if (upToDate) relisted.copy(folderModified = documents.lastModified(place.documentId)) else relisted
        )
    }

    companion object {
        /** DELETE's question for [items]. */
        fun deleteQuestion(items: List<Child>): String {
            val one = items.singleOrNull()
            if (one != null) {
                return if (one.isDirectory) "Delete the folder ${one.name} and everything in it?" else "Delete ${one.name}?"
            }
            val files = items.count { !it.isDirectory }
            val folders = items.size - files
            val what = listOfNotNull(
                files.takeIf { it > 0 }?.let { if (it == 1) "1 file" else "$it files" },
                folders.takeIf { it > 0 }?.let { if (it == 1) "1 folder" else "$it folders" }
            ).joinToString(" and ")
            return if (folders > 0) "Delete $what? Folders go with everything in them." else "Delete $what?"
        }
    }
}
