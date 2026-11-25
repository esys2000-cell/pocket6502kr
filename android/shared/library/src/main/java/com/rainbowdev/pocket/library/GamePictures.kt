package com.rainbowdev.pocket.library

import android.content.Context
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.RomChoices
import com.rainbowdev.pocket.core.anyMayTake
import com.rainbowdev.pocket.media.DiskFolder
import com.rainbowdev.pocket.media.DiskPlace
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
     * relative to [disks]). Uses the folder's saved file list if its cards
     * are built ([store]), else reads the folder once. Call off the main thread.
     */
    fun find(disks: DiskFolder, diskPath: String, catalog: DiskCatalog, store: LibraryStore, rules: GameRules, machines: FileMachines, roms: RomChoices, models: ModelCatalog, slots: List<MediaSlot>): Lookup {
        val parts = diskPath.split('/').filter { it.isNotEmpty() }
        val fileName = parts.lastOrNull() ?: return Lookup.Problem("This file isn't in your library folder")
        var folder = DiskPlace.root(disks)
        for (name in parts.dropLast(1)) {
            val entries = disks.list(folder.documentId)
                ?: return Lookup.Problem("Can't read your library folder")
            val sub = entries.firstOrNull { it.isDirectory && it.name == name }
                ?: return Lookup.Problem("This file isn't in your library folder")
            folder = folder.inside(name, sub.documentId)
        }
        val snapshot = store.snapshot(folder.libraryKey)
        val names = snapshot?.files?.map { it.first }
            ?: disks.list(folder.documentId)
                ?.filter { !it.isDirectory && slots.anyMayTake(it.name) }
                ?.map { it.name }
            ?: return Lookup.Problem("Can't read your library folder")
        if (fileName !in names) return Lookup.Problem("This file isn't in your library folder")
        // Cards made as the library makes them, each file the machine it was recognised as, so the ids match.
        val folderFiles = snapshot?.folderFiles(machines, rules) ?: FolderFiles.BY_NAME
        val game = GameGrouper.build(names, catalog, rules, roms, models, slots, store.edits(folder.libraryKey), folderFiles)
            .firstOrNull { g -> g.presentDisks.any { it.fileName == fileName } }
            ?: return Lookup.Problem("This file isn't in your library folder")
        return Lookup.Found(Target(folder.libraryKey, game, game.title))
    }
}
