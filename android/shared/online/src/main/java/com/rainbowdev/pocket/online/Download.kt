package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.core.FileSize
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * One download, from the tap on ⬇ to ✓ or ✕. Every step has its own
 * words on the row ([DownloadText]), so a tap always shows something
 * at once and a slow or failed download says so.
 */
sealed class DownloadState {
    /** Tapped: checking whether the file is already in the folder. */
    data object Starting : DownloadState()

    /** Waiting for one of the 3 download slots. */
    data object Queued : DownloadState()

    /** Asked the archive for the file, no answer yet. [sinceMs]: when it asked. */
    data class Connecting(val sinceMs: Long) : DownloadState()

    /**
     * Coming in. [fraction] 0–1, or null when the archive didn't say how big the
     * file is; [bytes] so far; [lastDataMs] when data last came.
     */
    data class InProgress(val fraction: Float?, val bytes: Long, val lastDataMs: Long) : DownloadState()

    /** All here; copying it into the user's folder. */
    data object Saving : DownloadState()

    /** A zip, all here; saving the disks inside it into the user's folder. */
    data object Unpacking : DownloadState()

    /** Stopped; [reason] is shown under the name. */
    data class Failed(val reason: String) : DownloadState()

    /** Saved; [saved] says what went into the folder. */
    data class Complete(val saved: SavedDownload = SavedDownload.AsItIs) : DownloadState()

    /** Between the tap and ✓ / ✕: the ⬇ can't be tapped again. */
    val active: Boolean
        get() = this is Starting || this is Queued || this is Connecting || this is InProgress ||
            this is Saving || this is Unpacking
}

/** The download couldn't be written to the user's folder (not a network problem). */
class SaveToFolderException(cause: Throwable?) : Exception(cause)

object DownloadText {
    /** No data for this long: the row says WAITING… */
    const val STALL_MS = 5_000L

    /** The short word on the right of the row, or null to show the file type. */
    fun label(state: DownloadState?, nowMs: Long): String? = when (state) {
        null -> null
        is DownloadState.Complete -> when (val saved = state.saved) {
            SavedDownload.AsItIs -> null
            is SavedDownload.Unpacked -> if (saved.disks.size == 1) "1 DISK" else "${saved.disks.size} DISKS"
            is SavedDownload.ZipWithoutDisks -> "ZIP KEPT"
        }
        DownloadState.Starting -> "STARTING"
        DownloadState.Queued -> "QUEUED"
        is DownloadState.Connecting ->
            if (nowMs - state.sinceMs >= STALL_MS) "WAITING…" else "CONNECTING"
        is DownloadState.InProgress -> when {
            nowMs - state.lastDataMs >= STALL_MS -> "WAITING…"
            state.fraction != null -> "${(state.fraction * 100).toInt().coerceIn(0, 99)}%"
            else -> FileSize.text(state.bytes)
        }
        DownloadState.Saving -> "SAVING"
        DownloadState.Unpacking -> "UNPACKING"
        is DownloadState.Failed -> "FAILED"
    }

    /** Most files a no-disk zip's row lists; the rest are counted. */
    const val MAX_LISTED_FILES = 4

    /**
     * What a finished row says under the name about [saved], from the zip
     * [zipName] holding the family's [media]: a heading and one line per
     * file. Null when there's nothing to add (a file saved as it is).
     */
    fun savedLines(saved: SavedDownload, zipName: String, media: OnlineMedia): SavedLines? = when (saved) {
        SavedDownload.AsItIs -> null
        is SavedDownload.Unpacked -> SavedLines(
            "Unpacked into your folder:",
            saved.disks.map { ZipUnpack.shortName(it.name, zipName) + if (it.kept) " (kept yours)" else "" }
        )
        is SavedDownload.ZipWithoutDisks -> {
            // Never "and 1 more": that line could have been the file.
            val listed = if (saved.files.size <= MAX_LISTED_FILES + 1) saved.files
                else saved.files.take(MAX_LISTED_FILES)
            // An archive the family can't open (ShrinkIt, on the Apple) often holds disks, just none the app can use.
            val none = if (saved.files.any { media.cantOpen(it) != null }) "No disks the app can use" else "No usable disks inside"
            SavedLines(
                if (saved.files.isEmpty()) "$none." else "$none. Contents:",
                listed.map { file -> media.cantOpen(file)?.let { "$file ($it: can't be opened)" } ?: file },
                more = saved.files.size - listed.size
            )
        }
    }

    /** Why a download from [siteName] failed, in plain words, with what to do in the browser. */
    fun failureReason(error: Throwable, siteName: String): String = "${failure(error, siteName)}. Tap ✕ to try again"

    /** Why a download from [siteName] failed, in plain words, as a sentence without its full stop. */
    fun failure(error: Throwable, siteName: String): String {
        val why = when (error) {
            is SaveToFolderException -> "Couldn't save it to your folder"
            is UnknownHostException, is NoRouteToHostException, is ConnectException ->
                "No connection to $siteName. Check your internet connection"
            is SocketTimeoutException -> "$siteName stopped answering"
            is SSLException -> "Couldn't connect to $siteName securely"
            is HttpStatusException -> when (error.code) {
                404 -> "This file is no longer on $siteName"
                in 500..599 -> "$siteName is having problems (error ${error.code})"
                else -> "$siteName refused the download (error ${error.code})"
            }
            else -> "The download stopped"
        }
        // A sentence, though [siteName] may start with "the".
        return why.replaceFirstChar(Char::uppercaseChar)
    }
}

/** The archive answered with a status other than 2xx. */
class HttpStatusException(val code: Int) : Exception("HTTP $code")

/**
 * A finished row's lines under the name: [heading], then each of [items]
 * with "▸ ", then "and [more] more" when the list was cut.
 */
data class SavedLines(val heading: String, val items: List<String>, val more: Int = 0)
