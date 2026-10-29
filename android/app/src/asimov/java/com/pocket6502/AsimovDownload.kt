package com.pocket6502

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * One Asimov download, from the tap on ⬇ to ✓ or ✕. Every step has its own
 * words on the row ([AsimovDownloadText]), so a tap always shows something
 * at once and a slow or failed download says so.
 */
sealed class DownloadState {
    /** Tapped: checking whether the file is already in the folder. */
    data object Starting : DownloadState()

    /** Waiting for one of the 3 download slots. */
    data object Queued : DownloadState()

    /** Asked Asimov for the file, no answer yet. [sinceMs]: when it asked. */
    data class Connecting(val sinceMs: Long) : DownloadState()

    /**
     * Coming in. [fraction] 0–1, or null when Asimov didn't say how big the
     * file is; [bytes] so far; [lastDataMs] when data last came.
     */
    data class InProgress(val fraction: Float?, val bytes: Long, val lastDataMs: Long) : DownloadState()

    /** All here; copying it into the user's folder. */
    data object Saving : DownloadState()

    /** A zip, all here; saving the disks inside it into the user's folder. */
    data object Unpacking : DownloadState()

    /** Stopped; [reason] is shown under the name. */
    data class Failed(val reason: String) : DownloadState()

    /** Saved. [disks]: what a zip was unpacked into (empty for any other file). */
    data class Complete(val disks: List<UnpackedDisk> = emptyList()) : DownloadState()

    /** Between the tap and ✓ / ✕: the ⬇ can't be tapped again. */
    val active: Boolean
        get() = this is Starting || this is Queued || this is Connecting || this is InProgress ||
            this is Saving || this is Unpacking
}

/** The download couldn't be written to the user's folder (not a network problem). */
class SaveToFolderException(cause: Throwable?) : Exception(cause)

object AsimovDownloadText {
    /** No data for this long: the row says WAITING… */
    const val STALL_MS = 5_000L

    /** The short word on the right of the row, or null to show the file type. */
    fun label(state: DownloadState?, nowMs: Long): String? = when (state) {
        null -> null
        is DownloadState.Complete -> when (val n = state.disks.size) {
            0 -> null
            1 -> "1 DISK"
            else -> "$n DISKS"
        }
        DownloadState.Starting -> "STARTING"
        DownloadState.Queued -> "QUEUED"
        is DownloadState.Connecting ->
            if (nowMs - state.sinceMs >= STALL_MS) "WAITING…" else "CONNECTING"
        is DownloadState.InProgress -> when {
            nowMs - state.lastDataMs >= STALL_MS -> "WAITING…"
            state.fraction != null -> "${(state.fraction * 100).toInt().coerceIn(0, 99)}%"
            else -> size(state.bytes)
        }
        DownloadState.Saving -> "SAVING"
        DownloadState.Unpacking -> "UNPACKING"
        is DownloadState.Failed -> "FAILED"
    }

    /** 84 KB, 1.2 MB. */
    fun size(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> "%.1f MB".format(java.util.Locale.ROOT, bytes / (1024.0 * 1024.0))
    }

    /** Why a download failed, in plain words, with what to do. */
    fun failureReason(error: Throwable): String {
        val why = when (error) {
            is SaveToFolderException -> "Couldn't save it to your folder"
            is UnknownHostException, is NoRouteToHostException, is ConnectException ->
                "No connection to Asimov. Check your internet"
            is SocketTimeoutException -> "Asimov stopped answering"
            is SSLException -> "Couldn't connect to Asimov securely"
            is HttpStatusException -> when (error.code) {
                404 -> "This file is no longer on Asimov"
                in 500..599 -> "Asimov is having problems (error ${error.code})"
                else -> "Asimov refused it (error ${error.code})"
            }
            else -> "The download stopped"
        }
        return "$why. Tap ✕ to try again"
    }
}

/** Asimov answered with a status other than 2xx. */
class HttpStatusException(val code: Int) : Exception("HTTP $code")
