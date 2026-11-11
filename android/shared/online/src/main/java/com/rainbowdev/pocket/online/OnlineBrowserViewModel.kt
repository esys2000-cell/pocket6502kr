package com.rainbowdev.pocket.online

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.child
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.util.zip.ZipFile

/** An [OnlineBrowser]'s listing and downloads, from [source] into the user's folder. */
class OnlineBrowserViewModel<P : Any>(private val context: Context, private val source: OnlineSource<P>) {

    companion object {
        private const val TEMPORARY_FILE_PREFIX = "online_download_"
        private const val TEMPORARY_FILE_SUFFIX = ".part"
        /** How often a running download updates its row. */
        private const val REPORT_EVERY_MS = 250L

        suspend fun cleanupTemporaryFiles(context: Context) {
            withContext(Dispatchers.IO) {
                context.cacheDir.listFiles()
                    ?.filter {
                        it.name.startsWith(TEMPORARY_FILE_PREFIX) &&
                            it.name.endsWith(TEMPORARY_FILE_SUFFIX)
                    }
                    ?.forEach { it.delete() }
            }
        }
    }

    private var scopeJob = SupervisorJob()
    private var scope = CoroutineScope(scopeJob + Dispatchers.Main)
    private val downloadSemaphore = Semaphore(3)
    private var listingJob: Job? = null

    val downloadStates: SnapshotStateMap<String, DownloadState> = mutableStateMapOf()
    var entries by mutableStateOf<List<OnlineEntry<P>>>(emptyList())
    var loading by mutableStateOf(true)
    var errorMsg by mutableStateOf<String?>(null)

    /** A download waiting on REPLACE FILE?: the file is already in the folder. */
    data class PendingReplace(val entry: OnlineEntry.File, val folder: DiskPlace, val onRefreshFolder: () -> Unit)

    var pendingReplace by mutableStateOf<PendingReplace?>(null)
        private set

    /**
     * DOWNLOAD tapped: asks first if a file of that name is already in
     * [targetFolder], instead of Android saving a "name (1).dsk" copy.
     */
    fun requestDownload(entry: OnlineEntry.File, targetFolder: DiskPlace, onRefreshFolder: () -> Unit) {
        val key = entry.url
        if (downloadStates[key]?.active == true) return
        // Shown at once: the folder check below can take a second or two.
        downloadStates[key] = DownloadState.Starting
        // A zip is unpacked, so the zip's own name isn't saved: its disks are
        // checked once it's here (REPLACE DISK FILES?).
        if (Packing.isZip(entry.name)) {
            startDownload(entry, targetFolder, onRefreshFolder, replace = false)
            return
        }
        scope.launch {
            val exists = withContext(Dispatchers.IO) {
                targetFolder.disks.child(targetFolder.documentId, entry.name)?.isDirectory == false
            }
            if (exists) {
                downloadStates.remove(key)
                pendingReplace = PendingReplace(entry, targetFolder, onRefreshFolder)
            } else {
                startDownload(entry, targetFolder, onRefreshFolder, replace = false)
            }
        }
    }

    fun confirmReplace() {
        val p = pendingReplace ?: return
        pendingReplace = null
        startDownload(p.entry, p.folder, p.onRefreshFolder, replace = true)
    }

    fun cancelReplace() { pendingReplace = null }

    /** Lists [place] into [entries]; a listing still coming for another place is dropped. */
    fun open(place: P) {
        listingJob?.cancel()
        loading = true
        errorMsg = null
        listingJob = scope.launch {
            try {
                entries = withContext(Dispatchers.IO) { source.list(place) }
                loading = false
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                errorMsg = e.message ?: "Network error"
                loading = false
            }
        }
    }

    private fun startDownload(
        entry: OnlineEntry.File,
        targetFolder: DiskPlace,
        onRefreshFolder: () -> Unit,
        replace: Boolean
    ) {
        val key = entry.url
        val existing = downloadStates[key]
        if (existing != null && existing.active && existing !is DownloadState.Starting) return

        downloadStates[key] = DownloadState.Queued
        scope.launch {
            // Only a file this download made is deleted on failure, never the user's.
            var outputDocument: String? = null
            val temporaryFile = File(
                context.cacheDir,
                "$TEMPORARY_FILE_PREFIX${key.hashCode()}_${System.nanoTime()}$TEMPORARY_FILE_SUFFIX"
            )
            try {
                downloadSemaphore.withPermit {
                    downloadStates[key] = DownloadState.Connecting(SystemClock.elapsedRealtime())
                    withContext(Dispatchers.IO) {
                        val connection = URL(entry.url).openConnection() as HttpURLConnection
                        connection.connectTimeout = 10000
                        connection.readTimeout = 30000
                        try {
                            connection.connect()
                            if (connection.responseCode !in 200..299) {
                                throw HttpStatusException(connection.responseCode)
                            }

                            val totalBytes = connection.contentLengthLong
                            fun report(read: Long) {
                                val fraction = if (totalBytes > 0) {
                                    (read.toFloat() / totalBytes).coerceIn(0f, 0.99f)
                                } else null
                                downloadStates[key] = DownloadState.InProgress(
                                    fraction, read, SystemClock.elapsedRealtime()
                                )
                            }
                            withContext(Dispatchers.Main) { report(0) }
                            connection.inputStream.use { input ->
                                FileOutputStream(temporaryFile).use { output ->
                                    val buffer = ByteArray(32 * 1024)
                                    var totalRead = 0L
                                    var lastReportMs = 0L
                                    while (true) {
                                        val bytesRead = input.read(buffer)
                                        if (bytesRead < 0) break
                                        output.write(buffer, 0, bytesRead)
                                        totalRead += bytesRead
                                        // Often enough for the bar, the % and WAITING… to
                                        // follow, without a screen update per 32 KB.
                                        val now = SystemClock.elapsedRealtime()
                                        if (now - lastReportMs >= REPORT_EVERY_MS) {
                                            lastReportMs = now
                                            val read = totalRead
                                            withContext(Dispatchers.Main) { report(read) }
                                        }
                                    }
                                }
                            }
                        } finally {
                            connection.disconnect()
                        }

                    }
                }

                val isZip = Packing.isZip(entry.name)
                // Null for any other file, and for a zip that can't be read.
                val zipFiles = if (isZip) withContext(Dispatchers.IO) { zipFileNames(temporaryFile) } else null
                val disks = zipFiles?.let { ZipUnpack.disks(it, source.media) }.orEmpty()
                if (disks.isEmpty()) {
                    // Any other file, or a zip with no disk in it: saved as it is.
                    var overwrite = replace
                    if (isZip) {
                        // Zips skip the check before downloading (what's saved isn't
                        // known until it's here), so a zip saved whole is checked now.
                        val inFolder = withContext(Dispatchers.IO) { folderFiles(targetFolder) }
                        if (ZipUnpack.clashes(listOf(entry.name), inFolder.keys).isNotEmpty()) {
                            if (askAboutClashes(entry, listOf(entry.name)) != ClashChoice.REPLACE) {
                                downloadStates.remove(key)
                                return@launch
                            }
                            overwrite = true
                        }
                    }
                    downloadStates[key] = DownloadState.Saving
                    withContext(Dispatchers.IO) {
                        saveWhole(entry, targetFolder, temporaryFile, overwrite) { outputDocument = it }
                    }
                    downloadStates[key] = DownloadState.Complete(
                        zipFiles?.let(SavedDownload::ZipWithoutDisks) ?: SavedDownload.AsItIs
                    )
                } else {
                    downloadStates[key] = DownloadState.Unpacking
                    val inFolder = withContext(Dispatchers.IO) { folderFiles(targetFolder) }
                    val clashes = ZipUnpack.clashes(disks, inFolder.keys)
                    val choice = if (clashes.isEmpty()) ClashChoice.REPLACE else askAboutClashes(entry, clashes)
                    if (choice == ClashChoice.CANCEL) {
                        downloadStates.remove(key)
                        return@launch
                    }
                    val unpacked = withContext(Dispatchers.IO) {
                        unpack(temporaryFile, disks, targetFolder, inFolder, skipClashes = choice == ClashChoice.SKIP)
                    }
                    downloadStates[key] = DownloadState.Complete(SavedDownload.Unpacked(unpacked))
                }
                onRefreshFolder()
            } catch (e: CancellationException) {
                outputDocument?.let(targetFolder.disks::delete)
                downloadStates.remove(key)
                throw e
            } catch (e: Exception) {
                outputDocument?.let(targetFolder.disks::delete)
                downloadStates[key] = DownloadState.Failed(DownloadText.failureReason(e, source.siteName))
            } finally {
                temporaryFile.delete()
            }
        }
    }

    suspend fun cleanupTemporaryFiles() {
        cleanupTemporaryFiles(context)
    }

    /** REPLACE DISK FILES?: a downloaded zip has disks already in the folder. */
    data class PendingClash(val entry: OnlineEntry.File, val names: List<String>, val answer: CompletableDeferred<ClashChoice>)

    var pendingClash by mutableStateOf<PendingClash?>(null)
        private set

    fun answerClash(choice: ClashChoice) {
        val p = pendingClash ?: return
        pendingClash = null
        p.answer.complete(choice)
    }

    /** Shows REPLACE DISK FILES? and waits; closing the browser counts as CANCEL. */
    private suspend fun askAboutClashes(entry: OnlineEntry.File, names: List<String>): ClashChoice {
        val answer = CompletableDeferred<ClashChoice>()
        pendingClash = PendingClash(entry, names, answer)
        return try {
            answer.await()
        } finally {
            if (pendingClash?.answer === answer) pendingClash = null
        }
    }

    /** The folder's files' document ids by name: one listing instead of a lookup per disk. */
    private fun folderFiles(folder: DiskPlace): Map<String, String> =
        folder.disks.list(folder.documentId).orEmpty()
            .filter { !it.isDirectory }
            .associate { it.name to it.documentId }

    /** The files in a downloaded zip ([ZipUnpack.fileNames]); null if it can't be read. */
    private fun zipFileNames(zipFile: File): List<String>? = runCatching {
        openZip(zipFile).use { zip -> ZipUnpack.fileNames(zip.entries().toList().map { it.name }) }
    }.getOrNull()

    /** Old zips often store names in the DOS code page, which UTF-8 can't read. */
    private fun openZip(file: File): ZipFile =
        runCatching { ZipFile(file).also { z -> z.entries().toList() } }
            .getOrElse { ZipFile(file, Charset.forName("IBM437")) }

    /** Saves the whole download under its own name (anything but a zip with disks). */
    private fun saveWhole(
        entry: OnlineEntry.File,
        targetFolder: DiskPlace,
        temporaryFile: File,
        replace: Boolean,
        onCreated: (documentId: String) -> Unit
    ) {
        val disks = targetFolder.disks
        // Downloaded to a temp file first, so the user's file is
        // only touched once the whole disk is here.
        try {
            val current = if (replace) {
                disks.child(targetFolder.documentId, entry.name)?.takeIf { !it.isDirectory }?.documentId
            } else null
            val target = current ?: disks.createFile(targetFolder.documentId, entry.name)
                ?.also(onCreated) ?: throw SaveToFolderException(null)
            val outputStream = disks.openTruncating(target)
            temporaryFile.inputStream().use { input -> outputStream.use { output -> input.copyTo(output) } }
        } catch (e: SaveToFolderException) {
            throw e
        } catch (e: Exception) {
            throw SaveToFolderException(e)
        }
    }

    /**
     * Saves [disks] from the zip into the folder. A disk already there is
     * replaced, or kept with [skipClashes]. If one fails, the disks this
     * made are deleted again and none of the user's are touched after it.
     */
    private fun unpack(
        zipFile: File,
        disks: List<String>,
        targetFolder: DiskPlace,
        inFolder: Map<String, String>,
        skipClashes: Boolean
    ): List<UnpackedDisk> {
        val disksHere = targetFolder.disks
        val byName = inFolder.entries.associate { (name, id) -> name.lowercase() to id }
        val created = mutableListOf<String>()
        try {
            openZip(zipFile).use { zip ->
                val entries = zip.entries().toList().filterNot { it.isDirectory }
                return disks.map { disk ->
                    val existing = byName[disk.lowercase()]
                    if (existing != null && skipClashes) return@map UnpackedDisk(disk, kept = true)
                    val zipEntry = entries.first { it.name.substringAfterLast('/').substringAfterLast('\\') == disk }
                    if (zipEntry.size > source.media.largestBytes) throw SaveToFolderException(null)
                    val target = existing ?: disksHere.createFile(targetFolder.documentId, disk)
                        ?.also { created += it } ?: throw SaveToFolderException(null)
                    zip.getInputStream(zipEntry).use { input ->
                        disksHere.openTruncating(target).use { output ->
                            copyCapped(input, output)
                        }
                    }
                    UnpackedDisk(disk)
                }
            }
        } catch (e: Exception) {
            created.forEach(disksHere::delete)
            throw if (e is SaveToFolderException) e else SaveToFolderException(e)
        }
    }

    /** Copies at most the family's largest file ([OnlineMedia.largestBytes]): a zip can claim any size. */
    private fun copyCapped(input: java.io.InputStream, output: java.io.OutputStream) {
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > source.media.largestBytes) throw SaveToFolderException(null)
            output.write(buffer, 0, n)
        }
    }

    fun cancel() {
        scopeJob.cancel()
        downloadStates.keys.removeAll { key -> downloadStates[key]?.active == true }
    }

    fun ensureActive() {
        if (!scopeJob.isActive) {
            scopeJob = SupervisorJob()
            scope = CoroutineScope(scopeJob + Dispatchers.Main)
        }
    }
}
