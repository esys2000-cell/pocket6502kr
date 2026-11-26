package com.pocket6502

import com.rainbowdev.pocket.online.DownloadText
import com.rainbowdev.pocket.online.OnlineFetch
import com.rainbowdev.pocket.roms.RomDownload
import com.rainbowdev.pocket.roms.RomDownloadProgress
import com.rainbowdev.pocket.roms.RomDownloadResult
import com.rainbowdev.pocket.roms.RomDownloads
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/**
 * ROM SETUP's GET over the online libraries' HTTP client ([fetch]), which
 * blocks: it waits on [io], never the caller's thread. A failure is said
 * in the words the online libraries use ([DownloadText.failure]).
 */
class OnlineRomDownloads(
    private val fetch: OnlineFetch,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : RomDownloads {
    override suspend fun download(download: RomDownload, into: File, progress: (RomDownloadProgress) -> Unit): RomDownloadResult = withContext(io) {
        try {
            fetch.fetch(download.url, into) { read, total -> progress(RomDownloadProgress(read, total.takeIf { it > 0 })) }
            RomDownloadResult.Done
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            into.delete()
            RomDownloadResult.Failed(DownloadText.failure(e, download.site))
        }
    }
}
