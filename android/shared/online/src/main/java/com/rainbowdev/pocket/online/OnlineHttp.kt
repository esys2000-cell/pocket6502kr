package com.rainbowdev.pocket.online

import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** An archive's pages as text, for a source that reads them to list its files ([OnlineHttp]; fixed pages in tests). */
fun interface OnlinePages {
    /** The page at [url] as text. Throws [HttpStatusException] for any status but 2xx, or an IOException. */
    fun text(url: String): String
}

/**
 * Reading an archive's pages, for its [OnlineSource], and its files, every
 * request saying it's the app's ([userAgent]: its name, version and home,
 * nothing of the phone's). Blocking: call it off the main thread.
 */
class OnlineHttp(private val userAgent: String) : OnlineFetch, OnlinePages {
    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 15_000
        const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
    }

    override fun text(url: String): String = connected(url, READ_TIMEOUT_MS) { connection ->
        connection.inputStream.bufferedReader().readText()
    }

    override suspend fun fetch(url: String, into: File, progress: suspend (read: Long, total: Long) -> Unit) {
        connected(url, DOWNLOAD_READ_TIMEOUT_MS) { connection ->
            val total = connection.contentLengthLong
            progress(0, total)
            connection.inputStream.use { input ->
                into.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        progress(read, total)
                    }
                }
            }
        }
    }

    private inline fun <T> connected(url: String, readTimeoutMs: Int, read: (HttpURLConnection) -> T): T {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = readTimeoutMs
        connection.setRequestProperty("User-Agent", userAgent)
        try {
            if (connection.responseCode !in 200..299) throw HttpStatusException(connection.responseCode)
            return read(connection)
        } finally {
            connection.disconnect()
        }
    }
}
