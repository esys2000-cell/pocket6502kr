package com.pocket6502.core

import android.net.Uri
import com.pocket6502.disk.DiskSlotManager
import java.io.File
import java.io.IOException

/**
 * The machine's drives as the boot, disk and save code sees them: D1, D2 and
 * the hard disk ([DRIVE_1] …), each holding a working copy of a user's file.
 * Files are named by URI string. [AppDrives] in the app; a fake in tests.
 */
interface Drives {
    companion object {
        const val DRIVE_1 = 1
        const val DRIVE_2 = 2
        const val DRIVE_HD = 7

        /** Every drive: D1, D2 and the hard disk. */
        val ALL = listOf(DRIVE_1, DRIVE_2, DRIVE_HD)

        /**
         * Largest disk file read in: the emulator's own limit is a 32 MB hard
         * disk plus a small header, so anything past 40 MB can't be a disk.
         */
        const val MAX_DISK_BYTES = 40L * 1024 * 1024
    }

    /** The disk's file name, or null when [drive] is empty. */
    fun fileName(drive: Int): String?
    /** Where the disk sits in the disk folder ("Games/x.dsk"), if known. */
    fun folderPath(drive: Int): String?
    fun hasDisk(drive: Int): Boolean
    /** The working copy the machine runs, or null when [drive] is empty. */
    fun workingCopy(drive: Int): File?
    /** The user's WRITE PROTECT, kept with the disk. */
    fun isWriteProtected(drive: Int): Boolean
    /** False when [drive] is empty. */
    fun setWriteProtected(drive: Int, on: Boolean): Boolean
    fun isSupported(fileName: String): Boolean
    /** The file name at the end of [uri], if it has one. */
    fun fileNameOf(uri: String): String?

    /**
     * Reads the user's file at [uri] for [drive], touching no drive, so a
     * missing file leaves the drive as it was. Throws
     * [DiskUnavailableException] or [DiskTooLargeException].
     */
    fun stage(uri: String, drive: Int, fileName: String): Staged

    /** A disk read by [stage], not yet in its drive. */
    interface Staged {
        /** Puts it in the drive (write the old disk back first); returns its working copy. */
        fun mount(folderPath: String?): File
        fun discard()
    }

    fun eject(drive: Int)
    /** The user's file the disk in [drive] came from (and writes back to); null for a save's private copy. */
    fun sourceUri(drive: Int): String?
    /** Hash of the user's file at [uri]; null if it can't be read (gone, no access). */
    fun hashOf(uri: String): String?
    /** Puts the user's file at [uri] in [drive] (throws if it can't be read). */
    fun mount(uri: String, drive: Int, fileName: String, folderPath: String?)
    /**
     * Puts [copy] (a save's disk copy) in [drive]. It writes back to
     * [sourceUri], whose content hashes to [sourceHash], if there is one.
     */
    fun mountCopy(copy: File, drive: Int, fileName: String, sourceUri: String?, sourceHash: String?, folderPath: String?)
    /**
     * Moves the disk in [from] to the empty drive [to], working copy, WRITE
     * PROTECT and all. Only with no machine running. False if [from] is
     * empty or [to] isn't.
     */
    fun move(from: Int, to: Int): Boolean
    /** Saves what the machine wrote to [drive]'s disk to the user's file. */
    fun writeBack(drive: Int): WriteBackResult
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

/** [Drives] on the app's [DiskSlotManager]. */
class AppDrives(private val slots: DiskSlotManager) : Drives {
    override fun fileName(drive: Int): String? = when (drive) {
        Drives.DRIVE_1 -> slots.currentDiskPath
        Drives.DRIVE_2 -> slots.currentDisk2Path
        Drives.DRIVE_HD -> slots.currentHdPath
        else -> null
    }
    override fun folderPath(drive: Int) = slots.folderPath(drive)
    override fun hasDisk(drive: Int) = slots.hasDisk(drive)
    override fun workingCopy(drive: Int) = slots.cachedDisk(drive)
    override fun isWriteProtected(drive: Int) = slots.isWriteProtected(drive)
    override fun setWriteProtected(drive: Int, on: Boolean) = slots.setWriteProtected(drive, on)
    override fun isSupported(fileName: String) = slots.isSupportedExtension(fileName)
    override fun fileNameOf(uri: String) = Uri.parse(uri).lastPathSegment?.substringAfterLast('/')

    override fun stage(uri: String, drive: Int, fileName: String): Drives.Staged {
        val parsed = Uri.parse(uri)
        val staged = slots.stageFromUri(parsed, drive, fileName)
        return object : Drives.Staged {
            override fun mount(folderPath: String?) = slots.mountStaged(staged, drive, fileName, parsed, folderPath)
            override fun discard() = slots.discardStaged(staged)
        }
    }

    override fun eject(drive: Int) { slots.ejectDisk(drive) }
    override fun sourceUri(drive: Int) = slots.lastLoadedUri(drive)?.toString()
    override fun hashOf(uri: String) = slots.hashOfUri(Uri.parse(uri))
    override fun mount(uri: String, drive: Int, fileName: String, folderPath: String?) {
        slots.mountFromUri(Uri.parse(uri), drive, fileName, folderPath)
    }
    override fun mountCopy(
        copy: File, drive: Int, fileName: String, sourceUri: String?, sourceHash: String?, folderPath: String?
    ) {
        slots.mountFromSnapshot(copy, drive, fileName, sourceUri?.let(Uri::parse), sourceHash, folderPath)
    }
    override fun move(from: Int, to: Int) = slots.moveDisk(from, to)
    override fun writeBack(drive: Int) = slots.writeBack(drive)
    override fun writeBackAll() = slots.writeBackAll()
}
