package com.rainbowdev.pocket.online

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.library.DownloadSaved
import com.rainbowdev.pocket.media.DiskPlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The browser's downloads, each row's [DownloadState] by its URL: a few at
 * a time, fetched ([OnlineFetch]) into [staging], then saved into the
 * user's folder ([DownloadSaver]), asking first when that would replace
 * the user's files. They run in [scope] until [close]; [clock] times
 * the rows (the screen's clock).
 */
class OnlineDownloads(
    private val siteName: String,
    private val fetch: OnlineFetch,
    private val saver: DownloadSaver,
    private val staging: DownloadStaging,
    scope: CoroutineScope,
    private val clock: () -> Long,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val main: CoroutineDispatcher = Dispatchers.Main
) {
    private val work = SupervisorJob(scope.coroutineContext[Job])
    private val scope = scope + work
    private val slots = Semaphore(MAX_RUNNING)

    val states: SnapshotStateMap<String, DownloadState> = mutableStateMapOf()

    /** A download waiting on REPLACE DISK FILE?: the file is already in the folder. */
    data class PendingReplace(val entry: OnlineEntry.File, val folder: DiskPlace, val onSaved: (DownloadSaved) -> Unit)

    var pendingReplace by mutableStateOf<PendingReplace?>(null)
        private set

    /** REPLACE DISK FILES?: a downloaded zip has disks already in the folder. */
    data class PendingClash(val entry: OnlineEntry.File, val names: List<String>, val answer: CompletableDeferred<ClashChoice>)

    var pendingClash by mutableStateOf<PendingClash?>(null)
        private set

    /**
     * DOWNLOAD tapped: asks first if a file of that name is already in
     * [folder], instead of Android saving a "name (1).dsk" copy.
     * [onSaved] is told what went into the folder once it's saved.
     */
    fun request(entry: OnlineEntry.File, folder: DiskPlace, onSaved: (DownloadSaved) -> Unit) {
        val key = entry.url
        if (states[key]?.active == true) return
        // Shown at once: the folder check below can take a second or two.
        states[key] = DownloadState.Starting
        // A zip is unpacked, so the zip's own name isn't saved: its disks are
        // checked once it's here (REPLACE DISK FILES?).
        if (Packing.isZip(entry.name)) {
            start(entry, folder, onSaved, replace = false)
            return
        }
        scope.launch {
            if (withContext(io) { saver.isInFolder(folder, entry.name) }) {
                states.remove(key)
                pendingReplace = PendingReplace(entry, folder, onSaved)
            } else {
                start(entry, folder, onSaved, replace = false)
            }
        }
    }

    fun confirmReplace() {
        val p = pendingReplace ?: return
        pendingReplace = null
        start(p.entry, p.folder, p.onSaved, replace = true)
    }

    fun cancelReplace() {
        pendingReplace = null
    }

    fun answerClash(choice: ClashChoice) {
        val p = pendingClash ?: return
        pendingClash = null
        p.answer.complete(choice)
    }

    /**
     * The browser closed: downloads running or waiting stop, a question not
     * answered is dropped, and every row shows ⬇ again. The disk folder's
     * game cards show what was saved.
     */
    fun close() {
        work.cancelChildren()
        pendingReplace = null
        states.clear()
    }

    private fun start(entry: OnlineEntry.File, folder: DiskPlace, onSaved: (DownloadSaved) -> Unit, replace: Boolean) {
        val key = entry.url
        val existing = states[key]
        if (existing != null && existing.active && existing !is DownloadState.Starting) return
        states[key] = DownloadState.Queued
        scope.launch {
            val download = staging.newFile(key)
            try {
                slots.withPermit {
                    states[key] = DownloadState.Connecting(clock())
                    withContext(io) { fetch.fetch(key, download, progressOf(key)) }
                }
                val saved = save(entry, download, folder, replace)
                if (saved == null) {
                    states.remove(key)
                    return@launch
                }
                states[key] = DownloadState.Complete(saved)
                onSaved(DownloadSaved(folder, saved.savedFiles(entry.name)))
            } catch (e: CancellationException) {
                states.remove(key)
                throw e
            } catch (e: Exception) {
                states[key] = DownloadState.Failed(DownloadText.failureReason(e, siteName))
            } finally {
                download.delete()
            }
        }
    }

    /** Shows [key]'s progress on its row: often enough for the bar, the % and WAITING… to follow, without a screen update per piece. */
    private fun progressOf(key: String): suspend (read: Long, total: Long) -> Unit {
        var lastReportMs: Long? = null
        return { read, total ->
            val now = clock()
            if (lastReportMs.let { it == null || now - it >= REPORT_EVERY_MS }) {
                lastReportMs = now
                val fraction = if (total > 0) (read.toFloat() / total).coerceIn(0f, 0.99f) else null
                withContext(main) { states[key] = DownloadState.InProgress(fraction, read, now) }
            }
        }
    }

    /** Saves [download] into [folder]: what was saved, or null if the user said CANCEL. */
    private suspend fun save(entry: OnlineEntry.File, download: File, folder: DiskPlace, replace: Boolean): SavedDownload? {
        val isZip = Packing.isZip(entry.name)
        // Null for any other file, and for a zip that can't be read.
        val zipFiles = if (isZip) withContext(io) { saver.zipFileNames(download) } else null
        val disks = zipFiles?.let(saver::disksIn).orEmpty()
        if (disks.isEmpty()) {
            // Any other file, or a zip with no disk in it: saved as it is.
            var overwrite = replace
            if (isZip) {
                // Zips skip the check before downloading (what's saved isn't
                // known until it's here), so a zip saved whole is checked now.
                val inFolder = withContext(io) { saver.folderFiles(folder) }
                if (ZipUnpack.clashes(listOf(entry.name), inFolder.keys).isNotEmpty()) {
                    if (askAboutClashes(entry, listOf(entry.name)) != ClashChoice.REPLACE) return null
                    overwrite = true
                }
            }
            states[entry.url] = DownloadState.Saving
            withContext(io) { saver.saveWhole(download, entry.name, folder, overwrite) }
            return zipFiles?.let(SavedDownload::ZipWithoutDisks) ?: SavedDownload.AsItIs
        }
        states[entry.url] = DownloadState.Unpacking
        val inFolder = withContext(io) { saver.folderFiles(folder) }
        val clashes = ZipUnpack.clashes(disks, inFolder.keys)
        val choice = if (clashes.isEmpty()) ClashChoice.REPLACE else askAboutClashes(entry, clashes)
        if (choice == ClashChoice.CANCEL) return null
        val unpacked = withContext(io) {
            saver.unpack(download, disks, folder, inFolder, skipClashes = choice == ClashChoice.SKIP)
        }
        return SavedDownload.Unpacked(unpacked)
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

    private companion object {
        const val MAX_RUNNING = 3
        /** How often a running download updates its row. */
        const val REPORT_EVERY_MS = 250L
    }
}
