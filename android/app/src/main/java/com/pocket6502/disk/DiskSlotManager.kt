package com.pocket6502.disk

import android.content.Context
import android.net.Uri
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
class DiskSlotManager(private val context: Context) {

    private class Slot(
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
         * Slot) starts without it, so ejecting or swapping clears it.
         */
        var writeProtect: Boolean = false
    }

    sealed class WriteBackResult {
        object Unchanged : WriteBackResult()
        data class Written(val fileName: String) : WriteBackResult()
        /** The changes could not reach the user's file; a copy was kept in app storage. */
        data class Rescued(val fileName: String, val reason: String) : WriteBackResult()
        /** The changes could not be saved anywhere. */
        data class Failed(val fileName: String, val reason: String) : WriteBackResult()
    }

    private val lock = Any()
    private val slots = mutableMapOf<Int, Slot>()

    val currentDiskPath: String? get() = synchronized(lock) { slots[DRIVE_1]?.fileName }
    val currentDisk2Path: String? get() = synchronized(lock) { slots[DRIVE_2]?.fileName }
    val currentHdPath: String? get() = synchronized(lock) { slots[DRIVE_HD]?.fileName }

    fun lastLoadedUri(drive: Int): Uri? = synchronized(lock) { slots[drive]?.sourceUri }

    /** Where the drive's disk sits in the disk folder, or null if unknown. */
    fun folderPath(drive: Int): String? = synchronized(lock) { slots[drive]?.folderPath }

    fun hasDisk(drive: Int): Boolean = synchronized(lock) { slots.containsKey(drive) }

    /** The user write-protected the disk in [drive] (false for an empty drive). */
    fun isWriteProtected(drive: Int): Boolean = synchronized(lock) { slots[drive]?.writeProtect == true }

    /**
     * Keeps the user's WRITE PROTECT for the disk in [drive], so it holds
     * before the machine runs and across a restart. False if the drive is empty.
     */
    fun setWriteProtected(drive: Int, on: Boolean): Boolean = synchronized(lock) {
        val slot = slots[drive] ?: return@synchronized false
        slot.writeProtect = on
        true
    }

    fun cachedDisk(drive: Int): File? = synchronized(lock) {
        slots[drive]?.cacheFile?.takeIf(File::exists)
    }

    fun cacheFileForDrive(drive: Int, fileName: String): File =
        File(context.filesDir, "${prefixFor(drive)}_cache.${workingExtension(fileName)}")

    /**
     * Copies the user's file into the drive's working copy and makes it the
     * mounted disk. The caller must have written back the previous disk first.
     */
    fun mountFromUri(uri: Uri, drive: Int, fileName: String, folderPath: String?): File =
        mountStaged(stageFromUri(uri, drive, fileName), drive, fileName, uri, folderPath)

    /** A disk copied in from the user's file, not yet in a drive (see [stageFromUri]). */
    class StagedDisk internal constructor(internal val file: File, internal val hash: String)

    /** The user's file couldn't be opened: renamed, moved or deleted since the folder was read. */
    class DiskUnavailableException(val fileName: String, cause: Throwable?) :
        IOException("Could not open $fileName", cause)

    /** The user's file is bigger than any disk the emulator can use ([MAX_DISK_BYTES]). */
    class DiskTooLargeException(val fileName: String) :
        IOException("$fileName is too large for an Apple II disk")

    /**
     * Copies the user's file into a staging file next to the working copies,
     * touching no drive. Lets a swap read the new disk *before* the old one
     * is taken out, so a missing or unreadable file leaves the drive as it was.
     * Throws [DiskUnavailableException] if the file can't be opened, and
     * [DiskTooLargeException] past [MAX_DISK_BYTES] (checked up front when
     * the storage reports a size, and while copying in case it doesn't).
     */
    fun stageFromUri(uri: Uri, drive: Int, fileName: String): StagedDisk {
        val staging = File(context.filesDir, "${prefixFor(drive)}_incoming.${workingExtension(fileName)}")
        val reported = reportedSize(uri)
        if (reported != null && reported > MAX_DISK_BYTES) throw DiskTooLargeException(fileName)
        val input = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            // Android says FileNotFound, IllegalArgument ("is not a child of")
            // or Security, depending on the storage: all mean "not there now".
            throw DiskUnavailableException(fileName, e)
        } ?: throw DiskUnavailableException(fileName, null)
        val hash = input.use { stream ->
            writeFileAtomically(staging) { output ->
                copyWithSha256(stream, output, MAX_DISK_BYTES) { DiskTooLargeException(fileName) }
            }
        }
        return StagedDisk(staging, hash)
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
    fun mountStaged(staged: StagedDisk, drive: Int, fileName: String, uri: Uri, folderPath: String?): File {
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
            slots[drive] = Slot(fileName, uri, outFile, newMountId(), staged.hash, folderPath)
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
        drive: Int,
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
            slots[drive] = Slot(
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
    fun ejectDisk(drive: Int) = synchronized(lock) {
        clearSlotLocked(drive, keepFile = null)
    }

    /**
     * Moves the disk in [from] to the empty drive [to], working copy, WRITE
     * PROTECT and all, so nothing it wrote is lost and it still writes back
     * to the user's file. Only while the emulator isn't running. False if
     * [from] is empty or [to] isn't.
     */
    fun moveDisk(from: Int, to: Int): Boolean = synchronized(lock) {
        val slot = slots[from] ?: return@synchronized false
        if (slots.containsKey(to)) return@synchronized false
        val outFile = cacheFileForDrive(to, slot.fileName)
        if (slot.cacheFile.exists() && !slot.cacheFile.renameTo(outFile)) {
            slot.cacheFile.inputStream().use { input ->
                writeFileAtomically(outFile) { output -> input.copyTo(output) }
            }
            slot.cacheFile.delete()
        }
        slots.remove(from)
        slots[to] = Slot(slot.fileName, slot.sourceUri, outFile, slot.mountId, slot.syncedHash, slot.folderPath)
            .also { it.writeProtect = slot.writeProtect }
        true
    }

    /**
     * Copies the working copy to the user's file if the game changed it.
     * Never call this while the emulator can write to the working copy: pause
     * it and call [com.pocket6502.core.EmulatorBridgeApi.nativeFlushDisks], or eject
     * or stop first.
     */
    fun writeBack(drive: Int): WriteBackResult {
        val slot = synchronized(lock) { slots[drive] } ?: return WriteBackResult.Unchanged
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

    fun writeBackAll(): List<WriteBackResult> =
        listOf(DRIVE_1, DRIVE_2, DRIVE_HD).map(::writeBack)

    /** SHA-256 of the user's file, or null if it can't be read (moved, deleted, no access). */
    fun hashOfUri(uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.use(::sha256)
    } catch (_: Exception) {
        null
    }

    fun isSupportedExtension(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in SUPPORTED_EXTENSIONS
    }

    // --- internals ---

    private fun clearSlotLocked(drive: Int, keepFile: File?) {
        val previous = slots.remove(drive) ?: return
        if (previous.cacheFile != keepFile) previous.cacheFile.delete()
    }

    /** Keeps changed disk data that couldn't be written to the user's file. */
    private fun rescue(slot: Slot) {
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

    private fun prefixFor(drive: Int) = when (drive) {
        DRIVE_HD -> "_hd"
        DRIVE_2 -> "_d2"
        else -> "_d1"
    }

    companion object {
        const val DRIVE_1 = 1
        const val DRIVE_2 = 2
        const val DRIVE_HD = 7

        const val RESCUE_DIR = "unsaved_disks"

        val SUPPORTED_EXTENSIONS = setOf("dsk", "do", "po", "nib", "woz", "2mg", "2img", "hdv", "zip", "gz")
        val PACKED_EXTENSIONS = setOf("zip", "gz")
        val HD_EXTENSIONS = setOf("hdv")

        /**
         * The extension used in working-copy names. Only a supported one, so a
         * file name can never point the copy outside app storage. A `.gz`
         * keeps the disk's own extension before it ("dsk.gz"): both emulators
         * tell what's inside a `.gz` only from that.
         */
        fun workingExtension(fileName: String): String {
            val extension = fileName.substringAfterLast('.', "").lowercase()
            require(extension in SUPPORTED_EXTENSIONS) { "Unsupported disk type: $fileName" }
            if (extension != "gz") return extension
            val inner = fileName.dropLast(3).substringAfterLast('.', "").lowercase()
            return if (inner in SUPPORTED_EXTENSIONS - PACKED_EXTENSIONS) "$inner.gz" else extension
        }

        /**
         * Largest disk file read in: the emulator's own limit is a 32 MB hard
         * disk plus a small header, so anything past 40 MB can't be a disk.
         */
        const val MAX_DISK_BYTES = 40L * 1024 * 1024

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
