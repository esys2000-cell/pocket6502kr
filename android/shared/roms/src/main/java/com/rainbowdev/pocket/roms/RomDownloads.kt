package com.rainbowdev.pocket.roms

import java.io.File

/**
 * Fetches a file a [RomSpec] says where to get ([RomSpec.download]): the
 * online flavour's, over the internet; none in a build without it, whose
 * ROM SETUP then says where to get the file instead. Safe to call from the
 * main thread: it does its waiting elsewhere.
 */
fun interface RomDownloads {
    /** [download]'s file into [into]. */
    suspend fun download(download: RomDownload, into: File): RomDownloadResult
}

/** What a [RomDownloads.download] came to. */
sealed interface RomDownloadResult {
    data object Done : RomDownloadResult

    /** It wasn't fetched, and [why], in the player's words ("No connection to whdload.de. Check your internet connection"). */
    data class Failed(val why: String) : RomDownloadResult
}
