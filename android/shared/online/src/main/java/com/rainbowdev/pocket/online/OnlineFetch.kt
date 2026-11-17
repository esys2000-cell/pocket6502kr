package com.rainbowdev.pocket.online

import java.io.File

/** Fetching a download into a file ([OnlineHttp]; files on disk in tests). */
fun interface OnlineFetch {
    /**
     * Streams [url] into [into], blocking: run it on an IO dispatcher.
     * [progress] hears once it's connected and after each piece read: the
     * bytes so far, and the total or -1 if the server doesn't say. Throws
     * [HttpStatusException] for any status but 2xx, or an IOException.
     */
    suspend fun fetch(url: String, into: File, progress: suspend (read: Long, total: Long) -> Unit)
}
