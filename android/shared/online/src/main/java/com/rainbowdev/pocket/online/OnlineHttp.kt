package com.rainbowdev.pocket.online

import java.net.HttpURLConnection
import java.net.URL

/** Reading an archive's pages, for its [OnlineSource]. Blocking: call it off the main thread. */
object OnlineHttp {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    /** The page at [url] as text. Throws [HttpStatusException] for any status but 2xx, or an IOException. */
    fun text(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        try {
            if (connection.responseCode !in 200..299) throw HttpStatusException(connection.responseCode)
            return connection.inputStream.bufferedReader().readText()
        } finally {
            connection.disconnect()
        }
    }
}
