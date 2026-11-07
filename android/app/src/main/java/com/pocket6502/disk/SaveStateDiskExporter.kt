package com.pocket6502.disk

import java.io.IOException

/**
 * Writes a save state's disk copies back into the user's disk folder, each
 * to the subfolder and file name it was loaded from (EXPORT DISKS).
 * [openFolder] opens the disk folder for each check or export.
 */
class SaveStateDiskExporter(
    private val openFolder: () -> DiskFolderAccess,
    private val snapshots: DiskSnapshots
) {

    /** One disk to write: [path] is relative to the disk folder, e.g. "Games/x.dsk". */
    data class Item(val path: String, val hash: String) {
        val fileName: String get() = path.substringAfterLast('/')
        val folders: List<String> get() = path.split('/').dropLast(1)
    }

    sealed class Check {
        /** [existing] are the paths already in the folder, which would be replaced. */
        data class Ready(val items: List<Item>, val existing: List<String>) : Check()
        data class Problem(val message: String) : Check()
    }

    sealed class Result {
        data class Saved(val count: Int) : Result()
        data class Problem(val message: String) : Result()
    }

    /** Looks at the folder without changing anything. */
    fun check(bookmark: GameBookmark): Check {
        val items = itemsFor(bookmark)
            ?: return Check.Problem("This save state was made before disks could be exported.")
        val root = when (val access = openRoot()) {
            is Access.Denied -> return Check.Problem(access.message)
            is Access.Granted -> access.root
        }
        return try {
            val existing = items.filter { item ->
                findExisting(root, item.folders)?.find(item.fileName) != null
            }.map { it.path }
            Check.Ready(items, existing)
        } catch (_: SecurityException) {
            Check.Problem(NO_ACCESS)
        }
    }

    /** Writes every item; the ones that fail are reported together. */
    fun export(items: List<Item>): Result {
        val root = when (val access = openRoot()) {
            is Access.Denied -> return Result.Problem(access.message)
            is Access.Granted -> access.root
        }
        var saved = 0
        val problems = mutableListOf<String>()
        for (item in items) {
            val problem = exportOne(root, item)
            if (problem == null) saved++ else problems += problem
        }
        if (problems.isEmpty()) return Result.Saved(saved)
        val lines = problems.distinct()
        val message = if (saved > 0) {
            (listOf("Saved $saved of ${items.size} disks.") + lines).joinToString("\n")
        } else {
            lines.joinToString("\n")
        }
        return Result.Problem(message)
    }

    /** Returns null on success, or the sentence to show. */
    private fun exportOne(root: DiskFolder, item: Item): String? {
        val name = item.fileName
        val snapshot = snapshots.file(item.hash)
        val intact = try {
            snapshot.exists() && DiskSlotManager.sha256(snapshot) == item.hash
        } catch (_: IOException) {
            false
        }
        if (!intact) return "This save state's copy of $name is missing or damaged."

        var created: DiskFolderFile? = null
        return try {
            var dir = root
            for (folder in item.folders) {
                dir = when (val found = dir.find(folder)) {
                    null -> dir.createFolder(folder)
                        ?: return "Couldn't create folder \"$folder\"."
                    is DiskFolderEntry.Folder -> found.folder
                    is DiskFolderEntry.File -> return "Couldn't create folder \"$folder\"."
                }
            }
            val target = when (val found = dir.find(name)) {
                null -> dir.createFile(name)?.also { created = it }
                    ?: return "Couldn't save $name."
                is DiskFolderEntry.File -> found.file
                is DiskFolderEntry.Folder -> return "Couldn't save $name."
            }
            target.openTruncating().use { output ->
                snapshot.inputStream().use { input -> input.copyTo(output) }
            }
            null
        } catch (_: SecurityException) {
            created?.delete()
            NO_ACCESS
        } catch (e: Exception) {
            created?.delete()
            if (isOutOfSpace(e)) "Not enough space to save $name." else "Couldn't save $name."
        }
    }

    private sealed class Access {
        class Granted(val root: DiskFolder) : Access()
        class Denied(val message: String) : Access()
    }

    private fun openRoot(): Access = when (val access = openFolder()) {
        is DiskFolderAccess.Ready -> Access.Granted(access.folder)
        DiskFolderAccess.NotChosen -> Access.Denied("Choose a disk folder first.")
        DiskFolderAccess.Unreachable -> Access.Denied(NO_ACCESS)
    }

    /** The folder at [folders] under [root], or null if any part is missing. */
    private fun findExisting(root: DiskFolder, folders: List<String>): DiskFolder? {
        var dir = root
        for (folder in folders) {
            dir = (dir.find(folder) as? DiskFolderEntry.Folder)?.folder ?: return null
        }
        return dir
    }

    private fun isOutOfSpace(e: Throwable): Boolean {
        var cause: Throwable? = e
        while (cause != null) {
            val text = cause.message.orEmpty()
            if ("ENOSPC" in text || "No space left" in text) return true
            cause = cause.cause
        }
        return false
    }

    companion object {
        private const val NO_ACCESS = "Can't reach your disk folder. Choose it again in DISK."

        /**
         * The disks to export, or null if any of them can't be: older save
         * states have no disk copy, or don't know where the disk came from.
         */
        fun itemsFor(bookmark: GameBookmark): List<Item>? {
            val disks = buildList {
                if (bookmark.hasDisk1) add(bookmark.diskPath to bookmark.diskHash)
                if (bookmark.disk2Uri != null || bookmark.disk2Hash != null) {
                    add(bookmark.disk2Path to bookmark.disk2Hash)
                }
                if (bookmark.hdUri != null || bookmark.hdHash != null) {
                    add(bookmark.hdPath to bookmark.hdHash)
                }
            }
            return disks.map { (path, hash) ->
                if (path.isNullOrEmpty() || hash == null) return null
                Item(path, hash)
            }
        }

        fun canExport(bookmark: GameBookmark): Boolean = itemsFor(bookmark) != null
    }
}
