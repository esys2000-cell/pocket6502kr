package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark

/**
 * The disk side of loading a save state: which disks it has, whether
 * loading would roll back a file the user changed since, and putting
 * exactly its disks in the drives.
 */
class SaveStateDisks(private val drives: Drives, private val files: SaveFiles) {

    sealed class Check {
        data object Ready : Check()
        /**
         * Loading needs the user's OK: [changed] disks will be rolled back to the
         * save's copy; [missing] disks are no longer in the user's folder, so
         * the game runs from the save's copy and its saves can't reach the folder.
         */
        data class NeedsConfirmation(val changed: List<String>, val missing: List<String>) : Check()
        data class Error(val message: String) : Check()
    }

    data class Disk(
        val drive: Int,
        val fileName: String,
        val uri: String?,
        val hash: String?,
        val folderPath: String?,
        val writeProtected: Boolean = false
    )

    fun disks(bookmark: GameBookmark): List<Disk> = buildList {
        if (bookmark.hasDisk1) {
            add(Disk(DiskSlotManager.DRIVE_1, bookmark.diskName, bookmark.diskUri.takeIf { it.isNotEmpty() },
                bookmark.diskHash, bookmark.diskPath, bookmark.diskWriteProtected))
        }
        bookmark.disk2Uri?.let { uri ->
            val name = bookmark.disk2Name ?: drives.fileNameOf(uri) ?: "disk2.dsk"
            add(Disk(DiskSlotManager.DRIVE_2, name, uri, bookmark.disk2Hash, bookmark.disk2Path, bookmark.disk2WriteProtected))
        }
        if (bookmark.hdUri != null || bookmark.hdHash != null) {
            val name = bookmark.hdName ?: bookmark.hdUri?.let(drives::fileNameOf) ?: "disk.hdv"
            add(Disk(DiskSlotManager.DRIVE_HD, name, bookmark.hdUri, bookmark.hdHash, bookmark.hdPath))
        }
    }

    /** The save's own copy of [disk], if it has one and it's still there. */
    private fun copyOf(disk: Disk): java.io.File? = disk.hash?.let(files::diskCopy)

    /** Would loading [bookmark] roll back or lose track of any of the user's files? */
    fun check(bookmark: GameBookmark): Check {
        val changed = mutableListOf<String>()
        val missing = mutableListOf<String>()
        for (disk in disks(bookmark)) {
            if (copyOf(disk) != null) {
                val userHash = disk.uri?.let(drives::hashOf)
                when {
                    userHash == null -> missing += disk.fileName
                    userHash != disk.hash -> changed += disk.fileName
                }
            } else if (disk.uri?.let(drives::hashOf) == null) {
                // Older save without a copy: the user's file is the only one.
                return Check.Error("Disk file not found: ${disk.fileName}")
            }
        }
        return if (changed.isEmpty() && missing.isEmpty()) Check.Ready else Check.NeedsConfirmation(changed, missing)
    }

    /**
     * Puts exactly [bookmark]'s disks in the drives; any other drive is
     * emptied. Adds what the user should know to [warnings]. Returns an
     * error message if the save can't be loaded. [allowRollback]: the user
     * agreed to roll changed files back; [confirmedMissing]: missing disks
     * the user already saw in the confirmation.
     */
    fun mount(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String>,
        warnings: MutableList<String>
    ): String? {
        val byDrive = disks(bookmark).associateBy { it.drive }
        for (drive in listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD)) {
            val disk = byDrive[drive]
            if (disk == null) {
                drives.eject(drive)
                continue
            }
            if (!drives.isSupported(disk.fileName)) return "Unsupported: ${disk.fileName}"
            val copy = copyOf(disk)
            if (copy != null) {
                val snapshotHash = disk.hash!!
                val userHash = disk.uri?.let(drives::hashOf)
                if (userHash != null && userHash != snapshotHash && !allowRollback) {
                    return "${disk.fileName} changed since the check. Load the save state again."
                }
                val reachableUri = if (userHash != null) disk.uri else null
                try {
                    drives.mountCopy(copy, drive, disk.fileName, reachableUri, userHash, disk.folderPath)
                } catch (e: Exception) {
                    return "Could not load the saved disk ${disk.fileName}: ${e.message}"
                }
                if (reachableUri == null) {
                    // Already explained in the confirmation. Only warn if the
                    // file went missing after the user confirmed (rare).
                    if (disk.fileName !in confirmedMissing) {
                        warnings += "\"${disk.fileName}\" is no longer in your disk folder. " +
                            "This save state has its own private copy of the disk, so you can still play. " +
                            "Anything written to the disk will only be saved to this private copy."
                    }
                } else if (userHash != snapshotHash) {
                    // Confirmed roll back: put the user's file back to the save's disk now.
                    writeBackMessage(drives.writeBack(drive))?.let { warnings += it }
                }
            } else {
                val uri = disk.uri ?: return "Disk file not found: ${disk.fileName}"
                try {
                    drives.mount(uri, drive, disk.fileName, disk.folderPath)
                } catch (_: Exception) {
                    drives.eject(drive)
                    return "Disk file not found: ${disk.fileName}"
                }
            }
            if (disk.writeProtected) drives.setWriteProtected(drive, true)
        }
        return null
    }
}
