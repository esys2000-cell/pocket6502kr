package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.DiskOperations
import com.rainbowdev.pocket.media.Drives
import com.rainbowdev.pocket.media.writeBackMessage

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

    /** What a save's [slot] held, under the name it's loaded as. */
    data class Disk(val slot: SlotId, val medium: SavedMedium, val fileName: String)

    /**
     * [bookmark]'s disks in [machineDrives], the drives of the model it runs
     * on. One saved without its name goes by its file's, else the slot's
     * [MediaSlot.unnamedFile].
     */
    fun disks(bookmark: GameBookmark, machineDrives: List<MediaSlot>): List<Disk> = machineDrives.mapNotNull { slot ->
        bookmark.media[slot.id]?.let { medium ->
            Disk(slot.id, medium, medium.name ?: medium.uri?.let(drives::fileNameOf) ?: slot.unnamedFile)
        }
    }

    /** The save's own copy of [disk], if it has one and it's still there. */
    private fun copyOf(disk: Disk): java.io.File? = disk.medium.hash?.let(files::diskCopy)

    /** Would loading [bookmark] (into [machineDrives]) roll back or lose track of any of the user's files? */
    fun check(bookmark: GameBookmark, machineDrives: List<MediaSlot>): Check {
        val changed = mutableListOf<String>()
        val missing = mutableListOf<String>()
        for (disk in disks(bookmark, machineDrives)) {
            if (copyOf(disk) != null) {
                val userHash = disk.medium.uri?.let(drives::hashOf)
                when {
                    userHash == null -> missing += disk.fileName
                    userHash != disk.medium.hash -> changed += disk.fileName
                }
            } else if (disk.medium.uri?.let(drives::hashOf) == null) {
                // Older save without a copy: the user's file is the only one.
                return Check.Error("Disk file not found: ${disk.fileName}")
            }
        }
        return if (changed.isEmpty() && missing.isEmpty()) Check.Ready else Check.NeedsConfirmation(changed, missing)
    }

    /**
     * Puts exactly [bookmark]'s disks in [machineDrives]; any other of them
     * is emptied, and other families' drives keep theirs. Adds what the user
     * should know to [warnings]. Returns an error message if the save can't
     * be loaded. [allowRollback]: the user
     * agreed to roll changed files back; [confirmedMissing]: missing disks
     * the user already saw in the confirmation.
     */
    fun mount(
        bookmark: GameBookmark,
        machineDrives: List<MediaSlot>,
        allowRollback: Boolean,
        confirmedMissing: List<String>,
        warnings: MutableList<String>
    ): String? {
        val byDrive = disks(bookmark, machineDrives).associateBy { it.slot }
        for (drive in machineDrives.map { it.id }) {
            val disk = byDrive[drive]
            if (disk == null) {
                drives.eject(drive)
                continue
            }
            if (!drives.slot(drive).mayTake(disk.fileName)) return DiskOperations.unsupportedMessage(disk.fileName)
            val copy = copyOf(disk)
            if (copy != null) {
                val snapshotHash = disk.medium.hash!!
                val userHash = disk.medium.uri?.let(drives::hashOf)
                if (userHash != null && userHash != snapshotHash && !allowRollback) {
                    return "${disk.fileName} has changed since it was checked. Load the save state again."
                }
                val reachableUri = if (userHash != null) disk.medium.uri else null
                try {
                    drives.mountCopy(copy, drive, disk.fileName, reachableUri, userHash, disk.medium.path)
                } catch (e: Exception) {
                    return "Could not load the saved disk ${disk.fileName}: ${e.message}"
                }
                if (reachableUri == null) {
                    // Already explained in the confirmation. Only warn if the
                    // file went missing after the user confirmed (rare).
                    if (disk.fileName !in confirmedMissing) {
                        warnings += "\"${disk.fileName}\" is no longer in your library folder. " +
                            "This save state has its own private copy of the file, so you can still play. " +
                            "Anything written to it will only be saved to this private copy."
                    }
                } else if (userHash != snapshotHash) {
                    // Confirmed roll back: put the user's file back to the save's disk now.
                    writeBackMessage(drives.writeBack(drive))?.let { warnings += it }
                }
            } else {
                val uri = disk.medium.uri ?: return "Disk file not found: ${disk.fileName}"
                try {
                    drives.mount(uri, drive, disk.fileName, disk.medium.path)
                } catch (_: Exception) {
                    drives.eject(drive)
                    return "Disk file not found: ${disk.fileName}"
                }
            }
            if (disk.medium.writeProtected) drives.setWriteProtected(drive, true)
        }
        return null
    }
}
