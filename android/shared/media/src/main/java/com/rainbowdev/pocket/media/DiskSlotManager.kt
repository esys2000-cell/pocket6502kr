package com.rainbowdev.pocket.media

import android.content.Context
import android.net.Uri
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.fileExtension
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tracks the disk in each drive and its private working copy.
 *
 * The emulator reads and writes the working copy (`<prefix>_cache.<ext>` in app
 * storage). Changes reach the user's own file only through [writeBack], which
 * behaves like a real floppy: whatever the game wrote ends up on the disk.
 *
 * For each drive we remember the hash of what the user's file contains as far
 * as we know (the *synced* hash). A write-back only happens when the working
 * copy's hash differs from it, so unchanged disks are never rewritten.
 */
class DiskSlotManager(
    private val context: Context,
    /** Every slot of the family's models: their working copies are named by [MediaSlot.filePrefix]. */
    val slots: List<MediaSlot>
) {

    private class MountedDisk(
        val fileName: String,
        val sourceUri: Uri?,
        val cacheFile: File,
        /** Unique per mount; names the rescue file so retries overwrite it. */
        val mountId: String,
        /** Hash of the user's file content as last read or written; null if unknown/missing. */
        var syncedHash: String?,
        /** Where the disk sits in the disk folder ("Games/x.dsk"); null if unknown. */
        val folderPath: String? = null
    ) {
        /**
         * WRITE PROTECT, as the user set it for this disk. A new disk (a new
         * MountedDisk) starts without it, so ejecting or swapping clears it.
         */
        var writeProtect: Boolean = false
    }

    private val lock = Any()
    private val mounted = mutableMapOf<SlotId, MountedDisk>()

    /** The disk's file name, or null when [drive] is empty. */
    fun fileName(drive: SlotId): String? = synchronized(lock) { mounted[drive]?.fileName }

    fun lastLoadedUri(drive: SlotId): Uri? = synchronized(lock) { mounted[drive]?.sourceUri }

    /** Where the drive's disk sits in the disk folder, or null if unknown. */
    fun folderPath(drive: SlotId): String? = synchronized(lock) { mounted[drive]?.folderPath }

    fun hasDisk(drive: SlotId): Boolean = synchronized(lock) { mounted.containsKey(drive) }

    /** The user write-protected the disk in [drive] (false for an empty drive). */
    fun isWriteProtected(drive: SlotId): Boolean = synchronized(lock) { mounted[drive]?.writeProtect == true }

    /**
     * Keeps the user's WRITE PROTECT for the disk in [drive], so it holds
     * before the machine runs and across a restart. False if the drive is empty.
     */
    fun setWriteProtected(drive: SlotId, on: Boolean): Boolean = synchronized(lock) {
        val slot = mounted[drive] ?: return@synchronized false
        slot.writeProtect = on
        true
    }

    fun cachedDisk(drive: SlotId): File? = synchronized(lock) {
        mounted[drive]?.cacheFile?.takeIf(File::exists)
    }

    fun cacheFileForDrive(drive: SlotId, fileName: String): File =
        File(context.filesDir, "${prefixFor(drive)}_cache.${workingExtension(slot(drive), fileName)}")

    /**
     * Copies the user's file into the drive's working copy and makes it the
     * mounted disk. The caller must have written back the previous disk first.
     */
    fun mountFromUri(uri: Uri, drive: SlotId, fileName: String, folderPath: String?): File =
        mountStaged(stageFromUri(uri, drive, fileName), drive, fileName, uri, folderPath)

    /** A disk copied in from the user's file, not yet in a drive (see [stageFromUri]). */
    class StagedDisk internal constructor(internal val file: File, internal val hash: String)

    /**
     * Copies the user's file into a staging file next to the working copies,
     * touching no drive. Lets a swap read the new disk *before* the old one
     * is taken out, so a missing or unreadable file leaves the drive as it was.
     * Throws [DiskUnavailableException] if the file can't be opened, and
     * [DiskTooLargeException] past the slot's [MediaSlot.maxBytes] (checked up front when
     * the storage reports a size, and while copying in case it doesn't), and
     * [DiskUnsupportedException] for a zip that holds no disk the drive takes.
     */
    fun stageFromUri(uri: Uri, drive: SlotId, fileName: String): StagedDisk {
        val staging = File(context.filesDir, "${prefixFor(drive)}_incoming.${workingExtension(slot(drive), fileName)}")
        val maxBytes = slot(drive).maxBytes
        val reported = reportedSize(uri)
        if (reported != null && reported > maxBytes) throw DiskTooLargeException(fileName, maxBytes)
        val input = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            // Android says FileNotFound, IllegalArgument ("is not a child of")
            // or Security, depending on the storage: all mean "not there now".
            throw DiskUnavailableException(fileName, e)
        } ?: throw DiskUnavailableException(fileName, null)
        val hash = input.use { stream ->
            writeFileAtomically(staging) { output ->
                copyWithSha256(stream, output, maxBytes) { DiskTooLargeException(fileName, maxBytes) }
            }
        }
        if (Packing.isZip(fileName)) requireDiskInZip(staging, slot(drive), fileName)
        return StagedDisk(staging, hash)
    }

    /** Throws when [staging], the zip [fileName], holds no disk [slot] takes or can't be read, deleting it first. */
    private fun requireDiskInZip(staging: File, slot: MediaSlot, fileName: String) {
        val disk = try {
            DiskUnpack(slot.formats).diskIn(fileName) { staging.inputStream() }
        } catch (e: IOException) {
            staging.delete()
            throw e
        }
        if (disk == null) {
            staging.delete()
            throw DiskUnsupportedException(fileName)
        }
    }

    /** The file size the storage reports, or null if it doesn't say. */
    private fun reportedSize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull()

    /**
     * Makes [staged] the drive's working copy and mounted disk. The caller
     * must have written back the previous disk first.
     */
    fun mountStaged(staged: StagedDisk, drive: SlotId, fileName: String, uri: Uri, folderPath: String?): File {
        val outFile = cacheFileForDrive(drive, fileName)
        synchronized(lock) {
            // Out of the drive before its working copy is replaced.
            clearSlotLocked(drive, keepFile = null)
            if (!staged.file.renameTo(outFile)) {
                staged.file.inputStream().use { input ->
                    writeFileAtomically(outFile) { output -> input.copyTo(output) }
                }
                staged.file.delete()
            }
            mounted[drive] = MountedDisk(fileName, uri, outFile, newMountId(), staged.hash, folderPath)
        }
        return outFile
    }

    /** Deletes a staged disk that won't be mounted. */
    fun discardStaged(staged: StagedDisk) {
        staged.file.delete()
    }

    /**
     * Mounts [source] (a bookmark's disk snapshot) as the drive's working copy.
     * [userFileHash] is what the user's file currently contains (null when the
     * file is missing). If it differs from the snapshot, the next [writeBack]
     * rolls the user's file back to the snapshot.
     */
    fun mountFromSnapshot(
        source: File,
        drive: SlotId,
        fileName: String,
        sourceUri: Uri?,
        userFileHash: String?,
        folderPath: String?
    ): File {
        val outFile = cacheFileForDrive(drive, fileName)
        source.inputStream().use { input ->
            writeFileAtomically(outFile) { output -> copyWithSha256(input, output) }
        }
        synchronized(lock) {
            clearSlotLocked(drive, keepFile = outFile)
            mounted[drive] = MountedDisk(
                fileName = fileName,
                sourceUri = sourceUri,
                cacheFile = outFile,
                mountId = newMountId(),
                syncedHash = userFileHash,
                folderPath = folderPath
            )
        }
        return outFile
    }

    /** Forgets the drive's disk and deletes its working copy. Write back first. */
    fun ejectDisk(drive: SlotId) = synchronized(lock) {
        clearSlotLocked(drive, keepFile = null)
    }

    /**
     * Moves the disk in [from] to the empty drive [to], working copy, WRITE
     * PROTECT and all, so nothing it wrote is lost and it still writes back
     * to the user's file. Only while the emulator isn't running. False if
     * [from] is empty or [to] isn't.
     */
    fun moveDisk(from: SlotId, to: SlotId): Boolean = synchronized(lock) {
        val slot = mounted[from] ?: return@synchronized false
        if (mounted.containsKey(to)) return@synchronized false
        val outFile = cacheFileForDrive(to, slot.fileName)
        if (slot.cacheFile.exists() && !slot.cacheFile.renameTo(outFile)) {
            slot.cacheFile.inputStream().use { input ->
                writeFileAtomically(outFile) { output -> input.copyTo(output) }
            }
            slot.cacheFile.delete()
        }
        mounted.remove(from)
        mounted[to] = MountedDisk(slot.fileName, slot.sourceUri, outFile, slot.mountId, slot.syncedHash, slot.folderPath)
            .also { it.writeProtect = slot.writeProtect }
        true
    }

    /**
     * Copies the working copy to the user's file if the game changed it.
     * Never call this while the emulator can write to the working copy: pause
     * it and call [com.rainbowdev.pocket.core.Engine.flushMedia], or eject
     * or stop first.
     */
    fun writeBack(drive: SlotId): WriteBackResult {
        val slot = synchronized(lock) { mounted[drive] } ?: return WriteBackResult.Unchanged
        val cache = slot.cacheFile
        if (!cache.exists()) return WriteBackResult.Unchanged

        val hash = try {
            sha256(cache)
        } catch (e: IOException) {
            return WriteBackResult.Failed(slot.fileName, e.message ?: "could not read working copy")
        }
        if (hash == synchronized(lock) { slot.syncedHash }) return WriteBackResult.Unchanged

        return try {
            val uri = slot.sourceUri ?: throw FileNotFoundException("original file not found")
            openTruncatingOutput(uri).use { output ->
                cache.inputStream().use { input -> input.copyTo(output) }
            }
            synchronized(lock) { slot.syncedHash = hash }
            WriteBackResult.Written(slot.fileName)
        } catch (e: Exception) {
            val reason = e.message ?: e.javaClass.simpleName
            try {
                rescue(slot)
                WriteBackResult.Rescued(slot.fileName, reason)
            } catch (rescueError: Exception) {
                WriteBackResult.Failed(
                    slot.fileName,
                    "$reason; could not keep a copy: ${rescueError.message}"
                )
            }
        }
    }

    fun writeBackAll(): List<WriteBackResult> = slots.map { writeBack(it.id) }

    /** SHA-256 of the user's file, or null if it can't be read (moved, deleted, no access). */
    fun hashOfUri(uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.use(::sha256)
    } catch (_: Exception) {
        null
    }

    // --- internals ---

    private fun clearSlotLocked(drive: SlotId, keepFile: File?) {
        val previous = mounted.remove(drive) ?: return
        if (previous.cacheFile != keepFile) previous.cacheFile.delete()
    }

    /** Keeps changed disk data that couldn't be written to the user's file. */
    private fun rescue(slot: MountedDisk) {
        val dir = File(context.filesDir, RESCUE_DIR).also { it.mkdirs() }
        val safeName = slot.fileName.replace(Regex("[^A-Za-z0-9._ -]"), "_")
        val target = File(dir, "${slot.mountId}_$safeName")
        slot.cacheFile.inputStream().use { input ->
            writeFileAtomically(target) { output -> copyWithSha256(input, output) }
        }
    }

    // Disk images keep their size when written, so a provider that ignores
    // truncation (the "w" fallback) still ends up with the correct bytes.
    private fun openTruncatingOutput(uri: Uri): OutputStream = context.contentResolver.openTruncatingOutput(uri)

    private fun newMountId(): String =
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) +
            "-" + java.util.UUID.randomUUID().toString().take(8)

    private fun slot(drive: SlotId) = slots.first { it.id == drive }
    private fun prefixFor(drive: SlotId) = slot(drive).filePrefix

    companion object {
        const val RESCUE_DIR = "unsaved_disks"

        /**
         * The extension used in [slot]'s working-copy names. Only one it may
         * take ([MediaSlot.mayTake]), so a file name can never point the copy outside app storage. A
         * `.gz` keeps the disk's own extension before it ("dsk.gz"): the
         * emulators tell what's inside a `.gz` only from that.
         */
        fun workingExtension(slot: MediaSlot, fileName: String): String {
            val disk = Packing.diskName(fileName)?.takeIf { slot.mayTake(fileName) }
                ?: throw IllegalArgumentException("Unsupported disk type: $fileName")
            val extension = fileExtension(fileName)
            return if (disk == fileName) extension else "${fileExtension(disk)}.$extension"
        }

        fun sha256(file: File): String = file.inputStream().use(::sha256)

        fun sha256(input: InputStream): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
            return digest.digest().toHex()
        }

        /**
         * Copies [input] to [output] and returns the SHA-256 of the bytes
         * copied. Past [maxBytes], stops and throws [tooLarge].
         */
        fun copyWithSha256(
            input: InputStream,
            output: OutputStream,
            maxBytes: Long = Long.MAX_VALUE,
            tooLarge: () -> Exception = { IOException("File is too large") }
        ): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw tooLarge()
                digest.update(buffer, 0, read)
                output.write(buffer, 0, read)
            }
            return digest.digest().toHex()
        }

        /** Writes to a temp file next to [target], syncs it, then renames over [target]. */
        fun <T> writeFileAtomically(target: File, write: (OutputStream) -> T): T {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".tmp")
            try {
                val result = FileOutputStream(tmp).use { fos ->
                    val value = write(fos)
                    fos.fd.sync()
                    value
                }
                if (!tmp.renameTo(target)) {
                    tmp.inputStream().use { src ->
                        target.outputStream().use { dst -> src.copyTo(dst) }
                    }
                    tmp.delete()
                }
                return result
            } catch (e: Exception) {
                tmp.delete()
                throw e
            }
        }

        private fun ByteArray.toHex(): String =
            joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
