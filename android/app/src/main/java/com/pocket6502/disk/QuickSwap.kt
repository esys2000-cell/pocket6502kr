package com.pocket6502.disk

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

/** A disk the quick swap menu can put in a drive. */
data class QuickSwapDisk(
    val name: String,
    val uri: Uri,
    /** Where it sits in the disk folder, e.g. "Games/Ultima V/disk2.dsk". */
    val folderPath: String
)

/** The quick swap menu for one drive: [disks] starts with the one in it. */
data class QuickSwapMenu(val drive: Int, val disks: List<QuickSwapDisk>)

object QuickSwap {
    /**
     * Lists the disks to offer for the disk at [folderPath] inside the disk
     * folder [rootUri]: the same game's other disks, or the whole folder when
     * none match (see [DiskSetMatcher]). Returns null when the folder or the
     * disk itself can't be found any more, so the caller opens the browser.
     * Slow (several storage queries): call it off the main thread.
     */
    fun menuFor(context: Context, rootUri: Uri, folderPath: String, drive: Int): QuickSwapMenu? {
        val segments = folderPath.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null
        var folder = DocumentFile.fromTreeUri(context, rootUri) ?: return null
        for (name in segments.dropLast(1)) {
            folder = folder.findFile(name)?.takeIf { it.isDirectory } ?: return null
        }
        val currentName = segments.last()
        val parentPath = segments.dropLast(1)

        val floppies = runCatching { folder.listFiles() }.getOrNull().orEmpty()
            .mapNotNull { file ->
                val name = file.name ?: return@mapNotNull null
                val ext = name.substringAfterLast('.', "").lowercase()
                if (!file.isFile || ext !in DiskSlotManager.SUPPORTED_EXTENSIONS ||
                    ext in DiskSlotManager.HD_EXTENSIONS
                ) return@mapNotNull null
                name to file.uri
            }
            .toMap()
        if (currentName !in floppies) return null

        val offered = DiskSetMatcher.disksToOffer(currentName, floppies.keys.toList())
        return QuickSwapMenu(
            drive = drive,
            disks = offered.map { name ->
                QuickSwapDisk(name, floppies.getValue(name), (parentPath + name).joinToString("/"))
            }
        )
    }
}
