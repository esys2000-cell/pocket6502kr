package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AsimovDownloadTextTest {
    private val now = 100_000L

    @Test
    fun aTapShowsSomethingAtOnce() {
        assertEquals("STARTING", AsimovDownloadText.label(DownloadState.Starting, now))
        assertTrue(DownloadState.Starting.active)
    }

    @Test
    fun anUntouchedOrFinishedRowShowsTheFileType() {
        assertNull(AsimovDownloadText.label(null, now))
        assertNull(AsimovDownloadText.label(DownloadState.Complete(), now))
        assertFalse(DownloadState.Complete().active)
    }

    @Test
    fun anUnpackedZipSaysHowManyDisks() {
        assertEquals("UNPACKING", AsimovDownloadText.label(DownloadState.Unpacking, now))
        assertTrue(DownloadState.Unpacking.active)
        val two = DownloadState.Complete(listOf(UnpackedDisk("a.dsk"), UnpackedDisk("b.dsk", kept = true)))
        assertEquals("2 DISKS", AsimovDownloadText.label(two, now))
        assertEquals("1 DISK", AsimovDownloadText.label(DownloadState.Complete(listOf(UnpackedDisk("a.dsk"))), now))
    }

    @Test
    fun connectingTurnsToWaitingAfterFiveSeconds() {
        val asked = DownloadState.Connecting(sinceMs = now - 4_999)
        assertEquals("CONNECTING", AsimovDownloadText.label(asked, now))
        assertEquals("WAITING…", AsimovDownloadText.label(asked, now + 1))
    }

    @Test
    fun aKnownSizeShowsThePercentNever100() {
        val state = DownloadState.InProgress(fraction = 0.42f, bytes = 60_000, lastDataMs = now)
        assertEquals("42%", AsimovDownloadText.label(state, now))
        val nearlyDone = DownloadState.InProgress(fraction = 0.999f, bytes = 1, lastDataMs = now)
        assertEquals("99%", AsimovDownloadText.label(nearlyDone, now))
    }

    @Test
    fun anUnknownSizeShowsHowMuchHasCome() {
        val state = DownloadState.InProgress(fraction = null, bytes = 86_016, lastDataMs = now)
        assertEquals("84 KB", AsimovDownloadText.label(state, now))
    }

    @Test
    fun noDataForFiveSecondsShowsWaiting() {
        val state = DownloadState.InProgress(fraction = 0.3f, bytes = 1, lastDataMs = now - AsimovDownloadText.STALL_MS)
        assertEquals("WAITING…", AsimovDownloadText.label(state, now))
    }

    @Test
    fun theOtherStepsHaveTheirOwnWords() {
        assertEquals("QUEUED", AsimovDownloadText.label(DownloadState.Queued, now))
        assertEquals("SAVING", AsimovDownloadText.label(DownloadState.Saving, now))
        assertEquals("FAILED", AsimovDownloadText.label(DownloadState.Failed("x"), now))
        assertFalse(DownloadState.Failed("x").active)
    }

    @Test
    fun sizes() {
        assertEquals("512 B", AsimovDownloadText.size(512))
        assertEquals("140 KB", AsimovDownloadText.size(143_360))
        assertEquals("1.5 MB", AsimovDownloadText.size(1_572_864))
    }

    @Test
    fun failuresSayWhyAndWhatToDo() {
        assertEquals(
            "No connection to Asimov. Check your internet. Tap ✕ to try again",
            AsimovDownloadText.failureReason(UnknownHostException("mirrors.apple2.org.za"))
        )
        assertEquals(
            "Asimov stopped answering. Tap ✕ to try again",
            AsimovDownloadText.failureReason(SocketTimeoutException())
        )
        assertEquals(
            "This file is no longer on Asimov. Tap ✕ to try again",
            AsimovDownloadText.failureReason(HttpStatusException(404))
        )
        assertEquals(
            "Asimov is having problems (error 503). Tap ✕ to try again",
            AsimovDownloadText.failureReason(HttpStatusException(503))
        )
        assertEquals(
            "Couldn't save it to your folder. Tap ✕ to try again",
            AsimovDownloadText.failureReason(SaveToFolderException(IOException("disk full")))
        )
        assertEquals(
            "The download stopped. Tap ✕ to try again",
            AsimovDownloadText.failureReason(IOException("unexpected end of stream"))
        )
    }
}
