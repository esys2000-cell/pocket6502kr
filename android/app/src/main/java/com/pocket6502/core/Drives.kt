package com.pocket6502.core

import android.net.Uri
import com.pocket6502.disk.DiskSlotManager
import java.io.File
import java.io.IOException

/**
 * The machine's drives as the boot, disk and save code sees them: its
 * [slots], each holding a working copy of a user's file. Files are named by
 * URI string. [AppDrives] in the app; a fake in tests.
 */
interface Drives {
    /** The machine's slots, in the order the screens list them. */
    val slots: List<MediaSlot>

    fun slot(id: SlotId): MediaSlot = slots.first { it.id == id }

    /** The slot BOOT puts a game of [kind] in. */
    fun bootSlot(kind: MediaKind): MediaSlot = slots.first { it.boots && it.kind == kind }

    companion object {
        /**
         * Largest disk file read in: the emulator's own limit is a 32 MB hard
         * disk plus a small header, so anything past 40 MB can't be a disk.
         */
        const val MAX_DISK_BYTES = 40L * 1024 * 1024
    }

    /** The disk's file name, or null when [drive] is empty. */
    fun fileName(drive: SlotId): String?
    /** Where the disk sits in the disk folder ("Games/x.dsk"), if known. */
    fun folderPath(drive: SlotId): String?
    fun hasDisk(drive: SlotId): Boolean
    /** The working copy the machine runs, or null when [drive] is empty. */
    fun workingCopy(drive: SlotId): File?
    /** The user's WRITE PROTECT, kept with the disk. */
    fun isWriteProtected(drive: SlotId): Boolean
    /** False when [drive] is empty. */
    fun setWriteProtected(drive: SlotId, on: Boolean): Boolean
    fun isSupported(fileName: String): Boolean
    /** The file name at the end of [uri], if it has one. */
    fun fileNameOf(uri: String): String?

    /**
     * Reads the user's file at [uri] for [drive], touching no drive, so a
     * missing file leaves the drive as it was. Throws
     * [DiskUnavailableException] or [DiskTooLargeException].
     */
    fun stage(uri: String, drive: SlotId, fileName: String): Staged

    /** A disk read by [stage], not yet in its drive. */
    interface Staged {
        /** Puts it in the drive (write the old disk back first); returns its working copy. */
        fun mount(folderPath: String?): File
        fun discard()
    }

    fun eject(drive: SlotId)
    /** The user's file the disk in [drive] came from (and writes back to); null for a save's private copy. */
    fun sourceUri(drive: SlotId): String?
    /** Hash of the user's file at [uri]; null if it can't be read (gone, no access). */
    fun hashOf(uri: String): String?
    /** Puts the user's file at [uri] in [drive] (throws if it can't be read). */
    fun mount(uri: String, drive: SlotId, fileName: String, folderPath: String?)
    /**
     * Puts [copy] (a save's disk copy) in [drive]. It writes back to
     * [sourceUri], whose content hashes to [sourceHash], if there is one.
     */
    fun mountCopy(copy: File, drive: SlotId, fileName: String, sourceUri: String?, sourceHash: String?, folderPath: String?)
    /**
     * Moves the disk in [from] to the empty drive [to], working copy, WRITE
     * PROTECT and all. Only with no machine running. False if [from] is
     * empty or [to] isn't.
     */
    fun move(from: SlotId, to: SlotId): Boolean
    /** Saves what the machine wrote to [drive]'s disk to the user's file. */
    fun writeBack(drive: SlotId): WriteBackResult
    fun writeBackAll(): List<WriteBackResult>
}

/** What a [Drives.writeBack] did with the disk's changes. */
sealed class WriteBackResult {
    object Unchanged : WriteBackResult()
    data class Written(val fileName: String) : WriteBackResult()
    /** The changes could not reach the user's file; a copy was kept in app storage. */
    data class Rescued(val fileName: String, val reason: String) : WriteBackResult()
    /** The changes could not be saved anywhere. */
    data class Failed(val fileName: String, val reason: String) : WriteBackResult()
}

/** The user's file couldn't be opened: renamed, moved or deleted since the folder was read. */
class DiskUnavailableException(val fileName: String, cause: Throwable?) :
    IOException("Could not open $fileName", cause)

/** The user's file is bigger than any disk the emulator can use ([Drives.MAX_DISK_BYTES]). */
class DiskTooLargeException(val fileName: String) :
    IOException("$fileName is too large for an Apple II disk")

/** What the user is told when a disk's changes didn't reach their file; null when all is well. */
fun writeBackMessage(result: WriteBackResult): String? = when (result) {
    is WriteBackResult.Rescued ->
        "Couldn't save changes to ${result.fileName} (${result.reason}). A copy was kept in app storage."
    is WriteBackResult.Failed ->
        "Couldn't save changes to ${result.fileName}: ${result.reason}"
    else -> null
}

fun writeBackMessages(results: List<WriteBackResult>): List<String> =
    results.mapNotNull(::writeBackMessage)

/**
 * [Drives] on the app's [DiskSlotManager], which keeps the family's slots;
 * the machine's are those of [model], the one in use.
 */
class AppDrives(private val manager: DiskSlotManager, private val model: () -> MachineModel) : Drives {
    override val slots: List<MediaSlot> get() = model().slots
    override fun fileName(drive: SlotId) = manager.fileName(drive)
    override fun folderPath(drive: SlotId) = manager.folderPath(drive)
    override fun hasDisk(drive: SlotId) = manager.hasDisk(drive)
    override fun workingCopy(drive: SlotId) = manager.cachedDisk(drive)
    override fun isWriteProtected(drive: SlotId) = manager.isWriteProtected(drive)
    override fun setWriteProtected(drive: SlotId, on: Boolean) = manager.setWriteProtected(drive, on)
    override fun isSupported(fileName: String) = manager.isSupportedExtension(fileName)
    override fun fileNameOf(uri: String) = Uri.parse(uri).lastPathSegment?.substringAfterLast('/')

    override fun stage(uri: String, drive: SlotId, fileName: String): Drives.Staged {
        val parsed = Uri.parse(uri)
        val staged = manager.stageFromUri(parsed, drive, fileName)
        return object : Drives.Staged {
            override fun mount(folderPath: String?) = manager.mountStaged(staged, drive, fileName, parsed, folderPath)
            override fun discard() = manager.discardStaged(staged)
        }
    }

    override fun eject(drive: SlotId) { manager.ejectDisk(drive) }
    override fun sourceUri(drive: SlotId) = manager.lastLoadedUri(drive)?.toString()
    override fun hashOf(uri: String) = manager.hashOfUri(Uri.parse(uri))
    override fun mount(uri: String, drive: SlotId, fileName: String, folderPath: String?) {
        manager.mountFromUri(Uri.parse(uri), drive, fileName, folderPath)
    }
    override fun mountCopy(
        copy: File, drive: SlotId, fileName: String, sourceUri: String?, sourceHash: String?, folderPath: String?
    ) {
        manager.mountFromSnapshot(copy, drive, fileName, sourceUri?.let(Uri::parse), sourceHash, folderPath)
    }
    override fun move(from: SlotId, to: SlotId) = manager.moveDisk(from, to)
    override fun writeBack(drive: SlotId) = manager.writeBack(drive)
    override fun writeBackAll() = manager.writeBackAll()
}
