package com.rainbowdev.pocket.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.DiskFormats
import com.rainbowdev.pocket.media.DiskNaming

/** A disk the quick swap menu can put in a drive. */
data class QuickSwapDisk(
    val name: String,
    val uri: Uri,
    /** Where it sits in the disk folder, e.g. "Games/Ultima V/disk2.dsk". */
    val folderPath: String
)

/** The quick swap menu for one drive: [disks] starts with the one in it. */
data class QuickSwapMenu(val drive: SlotId, val disks: List<QuickSwapDisk>)

object QuickSwap {
    /**
     * Lists the disks to offer for the disk at [folderPath] inside the disk
     * folder [rootUri]: the same game's other disks, or the whole folder when
     * none match, as the family's [naming] says. Returns null when the folder or the
     * disk itself can't be found any more, so the caller opens the browser.
     * Slow (several storage queries): call it off the main thread.
     */
    fun menuFor(context: Context, rootUri: Uri, folderPath: String, drive: SlotId, naming: DiskNaming): QuickSwapMenu? {
        val segments = folderPath.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null
        // One query per folder level (FolderLister), not one per file.
        var folderId = runCatching { DocumentsContract.getTreeDocumentId(rootUri) }.getOrNull() ?: return null
        for (name in segments.dropLast(1)) {
            val entries = FolderLister.list(context, rootUri, folderId) ?: return null
            folderId = entries.firstOrNull { it.isDirectory && it.name == name }?.documentId ?: return null
        }
        val currentName = segments.last()
        val parentPath = segments.dropLast(1)

        val floppies = FolderLister.list(context, rootUri, folderId).orEmpty()
            .filter { file ->
                !file.isDirectory && file.extension in DiskFormats.DISKS &&
                    file.extension !in DiskFormats.HARD_DISKS
            }
            .associate { it.name to it.uri }
        if (currentName !in floppies) return null

        val offered = naming.disksToOffer(currentName, floppies.keys.toList())
        return QuickSwapMenu(
            drive = drive,
            disks = offered.map { name ->
                QuickSwapDisk(name, floppies.getValue(name), (parentPath + name).joinToString("/"))
            }
        )
    }
}
