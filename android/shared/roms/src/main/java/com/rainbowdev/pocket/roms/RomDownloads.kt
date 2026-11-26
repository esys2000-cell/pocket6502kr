package com.rainbowdev.pocket.roms

import java.io.File

/**
 * Fetches a file a [RomSpec] says where to get ([RomSpec.download]): the
 * online flavour's, over the internet; none in a build without it, whose
 * ROM SETUP then says where to get the file instead. Safe to call from the
 * main thread: it does its waiting elsewhere.
 */
fun interface RomDownloads {
    /** [download]'s file into [into], telling [progress] how far it's come as it comes in (from any thread). */
    suspend fun download(download: RomDownload, into: File, progress: (RomDownloadProgress) -> Unit): RomDownloadResult
}

/** How much of a download has come in: [bytes], of [total] when the site said how big the file is. */
data class RomDownloadProgress(val bytes: Long, val total: Long?) {
    /** 0 to 1; null without a total. */
    val fraction: Float? get() = total?.takeIf { it > 0 }?.let { (bytes.toFloat() / it).coerceIn(0f, 1f) }
}

/** What a [RomDownloads.download] came to. */
sealed interface RomDownloadResult {
    data object Done : RomDownloadResult

    /** It wasn't fetched, and [why], in the player's words ("No connection to whdload.de. Check your internet connection"). */
    data class Failed(val why: String) : RomDownloadResult
}
