package com.rainbowdev.pocket.online

import java.io.File

/**
 * Where downloads land before they're saved into the user's folder: [dir],
 * the app's cache. The user's file is only touched once the whole download
 * is here. Blocking: call it off the main thread.
 */
class DownloadStaging(private val dir: File) {

    /** A new file for the download of [url]. */
    fun newFile(url: String): File = File(dir, "$PREFIX${url.hashCode()}_${System.nanoTime()}$SUFFIX")

    /** Deletes what downloads left behind (the app was closed mid-download). */
    fun clear() {
        dir.listFiles()?.filter { it.name.startsWith(PREFIX) && it.name.endsWith(SUFFIX) }?.forEach { it.delete() }
    }

    private companion object {
        const val PREFIX = "online_download_"
        const val SUFFIX = ".part"
    }
}
