package com.pocket6502.disk

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.IOException
import java.io.OutputStream

/**
 * Writes a save state's disk copies back into the user's disk folder, each
 * to the subfolder and file name it was loaded from (EXPORT DISKS).
 */
class SaveStateDiskExporter(
    private val context: Context,
    private val bookmarkManager: GameBookmarkManager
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
    fun check(folderUri: Uri?, bookmark: GameBookmark): Check {
        val items = itemsFor(bookmark)
            ?: return Check.Problem("This save state was made before disks could be exported.")
        val root = when (val access = openRoot(folderUri)) {
            is Access.Denied -> return Check.Problem(access.message)
            is Access.Granted -> access.root
        }
        return try {
            val existing = items.filter { item ->
                findExisting(root, item.folders)?.findFile(item.fileName) != null
            }.map { it.path }
            Check.Ready(items, existing)
        } catch (_: SecurityException) {
            Check.Problem(NO_ACCESS)
        }
    }

    /** Writes every item; the ones that fail are reported together. */
    fun export(folderUri: Uri?, items: List<Item>): Result {
        val root = when (val access = openRoot(folderUri)) {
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
    private fun exportOne(root: DocumentFile, item: Item): String? {
        val name = item.fileName
        val snapshot = bookmarkManager.diskSnapshotFile(item.hash)
        val intact = try {
            snapshot.exists() && DiskSlotManager.sha256(snapshot) == item.hash
        } catch (_: IOException) {
            false
        }
        if (!intact) return "This save state's copy of $name is missing or damaged."

        var created: DocumentFile? = null
        return try {
            var dir = root
            for (folder in item.folders) {
                val found = dir.findFile(folder)
                dir = when {
                    found == null -> dir.createDirectory(folder)
                        ?: return "Couldn't create folder \"$folder\"."
                    found.isDirectory -> found
                    else -> return "Couldn't create folder \"$folder\"."
                }
            }
            val target = when (val found = dir.findFile(name)) {
                null -> dir.createFile(MIME_TYPE, name)?.also { created = it }
                    ?: return "Couldn't save $name."
                else -> if (found.isFile) found else return "Couldn't save $name."
            }
            openTruncatingOutput(target.uri).use { output ->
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
        class Granted(val root: DocumentFile) : Access()
        class Denied(val message: String) : Access()
    }

    private fun openRoot(folderUri: Uri?): Access {
        folderUri ?: return Access.Denied("Choose a disk folder first.")
        return try {
            val root = DocumentFile.fromTreeUri(context, folderUri)
            if (root != null && root.exists() && root.isDirectory && root.canWrite()) {
                Access.Granted(root)
            } else {
                Access.Denied(NO_ACCESS)
            }
        } catch (_: Exception) {
            Access.Denied(NO_ACCESS)
        }
    }

    /** The folder at [folders] under [root], or null if any part is missing. */
    private fun findExisting(root: DocumentFile, folders: List<String>): DocumentFile? {
        var dir = root
        for (folder in folders) {
            dir = dir.findFile(folder)?.takeIf { it.isDirectory } ?: return null
        }
        return dir
    }

    private fun openTruncatingOutput(uri: Uri): OutputStream {
        val resolver = context.contentResolver
        // "wt" truncates; a few providers reject it, so fall back to "w".
        val stream = try {
            resolver.openOutputStream(uri, "wt")
        } catch (_: IllegalArgumentException) {
            resolver.openOutputStream(uri, "w")
        } catch (_: UnsupportedOperationException) {
            resolver.openOutputStream(uri, "w")
        }
        return stream ?: throw IOException("could not open file for writing")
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
        private const val MIME_TYPE = "application/octet-stream"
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
