package com.pocket6502

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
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
import java.net.URLDecoder

sealed class DownloadState {
    data object Queued : DownloadState()
    data class InProgress(val progress: Float) : DownloadState()
    data class Failed(val error: String?) : DownloadState()
    data object Complete : DownloadState()
}

data class AsimovEntry(
    val name: String,
    val isDirectory: Boolean,
    val url: String
)

class AsimovViewModel(private val context: Context) {

    companion object {
        const val BASE_URL =
            "https://mirrors.apple2.org.za/ftp.apple.asimov.net/images/"
        private const val TEMPORARY_FILE_PREFIX = "asimov_download_"
        private const val TEMPORARY_FILE_SUFFIX = ".part"
        private val diskExtensions = setOf(
            "dsk", "do", "po", "nib", "woz", "2mg", "hdv", "zip", "gz"
        )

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
    var entries by mutableStateOf<List<AsimovEntry>>(emptyList())
    var loading by mutableStateOf(true)
    var errorMsg by mutableStateOf<String?>(null)

    fun fetchListing(url: String) {
        listingJob?.cancel()
        loading = true
        errorMsg = null
        listingJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val connection = URL(url).openConnection() as HttpURLConnection
                    connection.connectTimeout = 10000
                    connection.readTimeout = 15000
                    try {
                        connection.inputStream.bufferedReader().readText()
                    } finally {
                        connection.disconnect()
                    }
                }
                val linkRegex = Regex(
                    """<a\s+href="([^"?]+)"[^>]*>""",
                    RegexOption.IGNORE_CASE
                )
                entries = linkRegex.findAll(result).mapNotNull { match ->
                    val href = match.groupValues[1]
                    if (
                        href == "../" ||
                        href.startsWith("/") ||
                        href.startsWith("http")
                    ) {
                        return@mapNotNull null
                    }
                    val isDirectory = href.endsWith("/")
                    val name = URLDecoder.decode(href.trimEnd('/'), "UTF-8")
                    if (!isDirectory) {
                        val extension = name.substringAfterLast('.', "").lowercase()
                        if (extension !in diskExtensions) return@mapNotNull null
                    }
                    AsimovEntry(name, isDirectory, url + href)
                }.toList().sortedWith(
                    compareBy({ !it.isDirectory }, { it.name.lowercase() })
                )
                loading = false
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                errorMsg = e.message ?: "Network error"
                loading = false
            }
        }
    }

    fun startDownload(
        entry: AsimovEntry,
        targetFolder: DocumentFile,
        onRefreshFolder: () -> Unit
    ) {
        val key = entry.url
        val existing = downloadStates[key]
        if (existing is DownloadState.Queued || existing is DownloadState.InProgress) {
            return
        }

        downloadStates[key] = DownloadState.Queued
        scope.launch {
            var outputDocument: DocumentFile? = null
            val temporaryFile = File(
                context.cacheDir,
                "$TEMPORARY_FILE_PREFIX${key.hashCode()}_${System.nanoTime()}$TEMPORARY_FILE_SUFFIX"
            )
            try {
                downloadSemaphore.withPermit {
                    downloadStates[key] = DownloadState.InProgress(0f)
                    withContext(Dispatchers.IO) {
                        val connection = URL(entry.url).openConnection() as HttpURLConnection
                        connection.connectTimeout = 10000
                        connection.readTimeout = 30000
                        try {
                            connection.connect()
                            if (connection.responseCode !in 200..299) {
                                throw Exception("HTTP ${connection.responseCode}")
                            }

                            val totalBytes = connection.contentLengthLong
                            connection.inputStream.use { input ->
                                FileOutputStream(temporaryFile).use { output ->
                                    val buffer = ByteArray(32 * 1024)
                                    var totalRead = 0L
                                    var lastReportedProgress = 0f
                                    while (true) {
                                        val bytesRead = input.read(buffer)
                                        if (bytesRead < 0) break
                                        output.write(buffer, 0, bytesRead)
                                        totalRead += bytesRead

                                        if (totalBytes > 0) {
                                            val progress = (totalRead.toFloat() / totalBytes)
                                                .coerceIn(0f, 0.99f)
                                            if (progress - lastReportedProgress >= 0.01f) {
                                                lastReportedProgress = progress
                                                withContext(Dispatchers.Main) {
                                                    downloadStates[key] =
                                                        DownloadState.InProgress(progress)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } finally {
                            connection.disconnect()
                        }

                        outputDocument = targetFolder.createFile(
                            "application/octet-stream",
                            entry.name
                        ) ?: throw Exception("Cannot create ${entry.name}")
                        val outputStream = context.contentResolver
                            .openOutputStream(outputDocument!!.uri)
                            ?: throw Exception("Cannot open ${entry.name}")
                        temporaryFile.inputStream().use { input ->
                            outputStream.use { output -> input.copyTo(output) }
                        }
                    }
                }

                downloadStates[key] = DownloadState.Complete
                onRefreshFolder()
            } catch (e: CancellationException) {
                outputDocument?.delete()
                downloadStates.remove(key)
                throw e
            } catch (e: Exception) {
                outputDocument?.delete()
                downloadStates[key] = DownloadState.Failed(e.message)
            } finally {
                temporaryFile.delete()
            }
        }
    }

    suspend fun cleanupTemporaryFiles() {
        cleanupTemporaryFiles(context)
    }

    fun cancel() {
        scopeJob.cancel()
        downloadStates.keys.removeAll { key ->
            val state = downloadStates[key]
            state is DownloadState.Queued || state is DownloadState.InProgress
        }
    }

    fun ensureActive() {
        if (!scopeJob.isActive) {
            scopeJob = SupervisorJob()
            scope = CoroutineScope(scopeJob + Dispatchers.Main)
        }
    }
}
