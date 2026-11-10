package com.rainbowdev.pocket.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.media.DiskFormats
import java.io.File
import java.security.MessageDigest

/**
 * Pictures set with SET AS PICTURE (DISK_BROWSER_DESIGN.md section 7): one
 * 280×192 JPEG per card, in app storage (never in the disk folder), stored
 * under the card's folder and game id, so swapping disks mid-game or
 * renaming a catalog disk keeps it.
 */
object GamePictures {

    fun file(context: Context, folderKey: String, gameId: String): File =
        file(LibraryStore.directory(context), folderKey, gameId)

    /** The picture file in the library kept in [libraryDir] ([LibraryStore]). */
    internal fun file(libraryDir: File, folderKey: String, gameId: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest("$folderKey\n$gameId".toByteArray())
        return File(File(libraryDir, "pictures"), digest.take(16).joinToString("") { "%02x".format(it) } + ".jpg")
    }

    /** The card a picture goes to. */
    data class Target(val folderKey: String, val game: LibraryGame, val title: String) {
        val gameId: String get() = game.id
    }

    sealed class Lookup {
        data class Found(val target: Target) : Lookup()
        data class Problem(val message: String) : Lookup()
    }

    /**
     * Finds the card holding the disk at [diskPath] ("Games/Ultima V/u5.dsk",
     * relative to the disk folder [treeUri]). Uses the folder's saved file list
     * if its cards are built ([store]), else reads the folder once. Call off the main thread.
     */
    fun find(context: Context, treeUri: Uri, diskPath: String, catalog: DiskCatalog, store: LibraryStore, rules: GameRules, slots: List<MediaSlot>): Lookup {
        val parts = diskPath.split('/').filter { it.isNotEmpty() }
        val fileName = parts.lastOrNull() ?: return Lookup.Problem("This disk isn't in your disk folder")
        var folderId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return Lookup.Problem("Can't read your disk folder")
        for (name in parts.dropLast(1)) {
            val entries = FolderLister.list(context, treeUri, folderId)
                ?: return Lookup.Problem("Can't read your disk folder")
            folderId = entries.firstOrNull { it.isDirectory && it.name == name }?.documentId
                ?: return Lookup.Problem("This disk isn't in your disk folder")
        }
        val folder = GameLibrary.Folder(treeUri, folderId, parts.dropLast(1))
        val names = store.snapshot(folder.key)?.files?.map { it.first }
            ?: FolderLister.list(context, treeUri, folderId)
                ?.filter { !it.isDirectory && it.extension in DiskFormats.DISKS }
                ?.map { it.name }
            ?: return Lookup.Problem("Can't read your disk folder")
        if (fileName !in names) return Lookup.Problem("This disk isn't in your disk folder")
        val game = GameGrouper.build(names, catalog, rules, slots, store.edits(folder.key))
            .firstOrNull { g -> g.presentDisks.any { it.fileName == fileName } }
            ?: return Lookup.Problem("This disk isn't in your disk folder")
        return Lookup.Found(Target(folder.key, game, game.title))
    }
}
