package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.media.DiskDocument
import com.rainbowdev.pocket.media.DiskFolder
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.folderAt
import kotlinx.coroutines.sync.withLock

/** A drive's disk, from its file [uri]: a rename or delete mustn't take that file away. */
data class DiskInUse(val drive: String, val fileName: String, val uri: String)

/**
 * RENAME and DELETE in the plain list: a folder is renamed, files and
 * folders are deleted, and what the library keeps for each folder
 * ([store]: its cards' listing, edits and pictures) follows. A renamed
 * folder's, and every built folder's inside it, moves to its new key; a
 * deleted folder's goes, and so does what its cards kept for a deleted
 * file. [cardIds] gives a folder's card ids, which its pictures are filed
 * under.
 *
 * Nothing is done to the file of a disk in a drive ([DiskInUse]): the drive
 * writes the game's changes back to it.
 *
 * Each call works in [DiskPlace] (the folder the list shows) and returns
 * what to tell the user when something wasn't done, or null when
 * everything was. Blocking: call off the main thread.
 */
class DiskFolderEditor(
    private val store: LibraryStore,
    private val cardIds: suspend (LibraryStore.Snapshot, LibraryEdits) -> Collection<String>
) {

    /** Renames [folder], in [place], to [newName] (trimmed). */
    suspend fun rename(folder: DiskDocument, newName: String, place: DiskPlace, inUse: List<DiskInUse>): String? {
        val documents = place.disks
        val name = newName.trim()
        if (name == folder.name) return null
        val others = documents.list(place.documentId)?.filter { it.documentId != folder.documentId }
            ?: return "Can't read this folder"
        FolderName.problem(name, others.map { it.name })?.let { return it }
        holding(documents, listOf(folder), inUse)?.let { return it }
        val before = documents.lastModified(place.documentId)
        val newId = documents.rename(folder.documentId, name) ?: return "Couldn't rename ${folder.name}"
        val listed = documents.list(place.documentId)
        // The storage may change the name it's given (a character it won't keep).
        val given = listed?.firstOrNull { it.documentId == newId }?.name ?: name
        store.writes.withLock {
            carryOver(documents, place.path + folder.name, place.path + given, newId)
            if (listed != null) relist(place, listed, before)
        }
        return null
    }

    /** Deletes [items], in [place]; a folder goes with everything in it. */
    suspend fun delete(items: List<DiskDocument>, place: DiskPlace, inUse: List<DiskInUse>): String? {
        if (items.isEmpty()) return null
        val documents = place.disks
        holding(documents, items, inUse)?.let { return it }
        val before = documents.lastModified(place.documentId)
        val failed = items.filterNot { documents.delete(it.documentId) }
        val listed = documents.list(place.documentId)
        store.writes.withLock {
            for (folder in items.filter { it.isDirectory && it !in failed }) {
                for (kept in store.snapshotsUnder(documents.treeUri, place.path + folder.name)) {
                    store.forgetFolder(kept.folderKey, cardIds(kept.snapshot, store.edits(kept.folderKey)))
                }
            }
            forgetFiles(place, items.filter { !it.isDirectory && it !in failed }.map { it.name })
            if (listed != null) relist(place, listed, before)
        }
        return when (failed.size) {
            0 -> null
            1 -> "Couldn't delete ${failed[0].name}"
            else -> "Couldn't delete ${failed.size} of them"
        }
    }

    /** What [place]'s cards kept for its deleted [files] goes ([LibraryEdits.withoutFiles]), with the pictures of cards left with none. */
    private fun forgetFiles(place: DiskPlace, files: List<String>) {
        if (files.isEmpty()) return
        val key = place.libraryKey
        val before = store.edits(key)
        val after = before.withoutFiles(files)
        if (after.edits != before && store.saveEdits(key, after.edits)) store.forgetCards(key, after.goneCards)
    }

    /** Why [items] can't be renamed or deleted: one is, or holds, a drive's disk. */
    private fun holding(documents: DiskFolder, items: List<DiskDocument>, inUse: List<DiskInUse>): String? {
        for (disk in inUse) {
            val diskId = documents.documentIdOf(disk.uri) ?: continue
            for (item in items) {
                if (diskId == item.documentId) {
                    return "${disk.fileName} is in ${disk.drive}. Eject it first."
                }
                if (item.isDirectory && documents.isInside(diskId, item.documentId)) {
                    return "${item.name} holds ${disk.fileName}, which is in ${disk.drive}. Eject it first."
                }
            }
        }
        return null
    }

    /**
     * Moves the records of every built folder at [from] or inside it to
     * where it is now, under [to] (the renamed folder, [renamedId]). One no
     * longer found there is forgotten.
     */
    private suspend fun carryOver(documents: DiskFolder, from: List<String>, to: List<String>, renamedId: String) {
        for (kept in store.snapshotsUnder(documents.treeUri, from)) {
            val below = kept.snapshot.path.drop(from.size)
            val ids = cardIds(kept.snapshot, store.edits(kept.folderKey))
            val id = documents.folderAt(below, fromId = renamedId)
            val listed = id?.let(documents::list)
            if (id == null || listed == null) {
                store.forgetFolder(kept.folderKey, ids)
                continue
            }
            val moved = kept.snapshot.relisted(listed).copy(path = to + below)
            store.moveFolder(kept.folderKey, LibraryStore.keyOf(documents.treeUri, id), moved, ids)
        }
    }

    /**
     * [place]'s saved listing after the change, from [listed]. Its cards
     * were up to date if its last-changed time was [before]'s: then they
     * still are, and it takes the new time, so no UPDATE is offered for
     * the change made here.
     */
    private fun relist(place: DiskPlace, listed: List<DiskDocument>, before: Long) {
        val key = place.libraryKey
        val snapshot = store.snapshot(key) ?: return
        val upToDate = snapshot.folderModified != 0L && snapshot.folderModified == before
        val relisted = snapshot.relisted(listed)
        store.saveSnapshot(
            key,
            if (upToDate) relisted.copy(folderModified = place.disks.lastModified(place.documentId)) else relisted
        )
    }

    companion object {
        /** DELETE's question for [items]. */
        fun deleteQuestion(items: List<DiskDocument>): String {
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
