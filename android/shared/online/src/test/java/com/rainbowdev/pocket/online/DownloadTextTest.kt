package com.rainbowdev.pocket.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DownloadTextTest {
    private val now = 100_000L

    @Test
    fun aTapShowsSomethingAtOnce() {
        assertEquals("STARTING", DownloadText.label(DownloadState.Starting, now))
        assertTrue(DownloadState.Starting.active)
    }

    @Test
    fun anUntouchedOrFinishedRowShowsTheFileType() {
        assertNull(DownloadText.label(null, now))
        assertNull(DownloadText.label(DownloadState.Complete(), now))
        assertFalse(DownloadState.Complete().active)
        assertNull(DownloadText.savedLines(SavedDownload.AsItIs, "game.dsk", ORB_MEDIA))
    }

    @Test
    fun anUnpackedZipSaysHowManyDisks() {
        assertEquals("UNPACKING", DownloadText.label(DownloadState.Unpacking, now))
        assertTrue(DownloadState.Unpacking.active)
        val two = SavedDownload.Unpacked(listOf(UnpackedDisk("game_d1.dsk"), UnpackedDisk("game_d2.dsk", kept = true)))
        assertEquals("2 DISKS", DownloadText.label(DownloadState.Complete(two), now))
        val one = SavedDownload.Unpacked(listOf(UnpackedDisk("a.dsk")))
        assertEquals("1 DISK", DownloadText.label(DownloadState.Complete(one), now))
        assertEquals(
            SavedLines("Unpacked into your folder:", listOf("d1.dsk", "d2.dsk (kept yours)")),
            DownloadText.savedLines(two, "game.zip", ORB_MEDIA)
        )
    }

    @Test
    fun aZipWithNoDisksSaysSoAndWhatItHolds() {
        val music = SavedDownload.ZipWithoutDisks(listOf("01 Alien Mind.mp3"))
        assertEquals("ZIP KEPT", DownloadText.label(DownloadState.Complete(music), now))
        assertEquals(
            SavedLines("No usable disks inside. Contents:", listOf("01 Alien Mind.mp3")),
            DownloadText.savedLines(music, "Alien_Mind_Soundtrack.zip", ORB_MEDIA)
        )
        assertEquals(
            SavedLines("No usable disks inside.", emptyList()),
            DownloadText.savedLines(SavedDownload.ZipWithoutDisks(emptyList()), "empty.zip", ORB_MEDIA)
        )
    }

    @Test
    fun anArchiveTheFamilyCantOpenIsNamedSo() {
        val shipwrecked = SavedDownload.ZipWithoutDisks(listOf("Shipwrecked.ORC", "readme.txt"))
        assertEquals(
            SavedLines(
                "No disks the app can use. Contents:",
                listOf("Shipwrecked.ORC (OrbArc: can't be opened)", "readme.txt")
            ),
            DownloadText.savedLines(shipwrecked, "Shipwrecked.zip", ORB_MEDIA)
        )
    }

    @Test
    fun aLongListIsCutWithACountButNeverToSayOneMore() {
        val five = SavedDownload.ZipWithoutDisks((1..5).map { "track$it.mp3" })
        assertEquals(
            SavedLines("No usable disks inside. Contents:", (1..5).map { "track$it.mp3" }),
            DownloadText.savedLines(five, "music.zip", ORB_MEDIA)
        )
        val seven = SavedDownload.ZipWithoutDisks((1..7).map { "track$it.mp3" })
        assertEquals(
            SavedLines("No usable disks inside. Contents:", (1..4).map { "track$it.mp3" }, more = 3),
            DownloadText.savedLines(seven, "music.zip", ORB_MEDIA)
        )
    }

    @Test
    fun connectingTurnsToWaitingAfterFiveSeconds() {
        val asked = DownloadState.Connecting(sinceMs = now - 4_999)
        assertEquals("CONNECTING", DownloadText.label(asked, now))
        assertEquals("WAITING…", DownloadText.label(asked, now + 1))
    }

    @Test
    fun aKnownSizeShowsThePercentNever100() {
        val state = DownloadState.InProgress(fraction = 0.42f, bytes = 60_000, lastDataMs = now)
        assertEquals("42%", DownloadText.label(state, now))
        val nearlyDone = DownloadState.InProgress(fraction = 0.999f, bytes = 1, lastDataMs = now)
        assertEquals("99%", DownloadText.label(nearlyDone, now))
    }

    @Test
    fun anUnknownSizeShowsHowMuchHasCome() {
        val state = DownloadState.InProgress(fraction = null, bytes = 86_016, lastDataMs = now)
        assertEquals("84 KB", DownloadText.label(state, now))
    }

    @Test
    fun noDataForFiveSecondsShowsWaiting() {
        val state = DownloadState.InProgress(fraction = 0.3f, bytes = 1, lastDataMs = now - DownloadText.STALL_MS)
        assertEquals("WAITING…", DownloadText.label(state, now))
    }

    @Test
    fun theOtherStepsHaveTheirOwnWords() {
        assertEquals("QUEUED", DownloadText.label(DownloadState.Queued, now))
        assertEquals("SAVING", DownloadText.label(DownloadState.Saving, now))
        assertEquals("FAILED", DownloadText.label(DownloadState.Failed("x"), now))
        assertFalse(DownloadState.Failed("x").active)
    }

    @Test
    fun sizes() {
        assertEquals("512 B", DownloadText.size(512))
        assertEquals("140 KB", DownloadText.size(143_360))
        assertEquals("1.5 MB", DownloadText.size(1_572_864))
    }

    @Test
    fun failuresSayWhyAndWhatToDo() {
        assertEquals(
            "No connection to the Orb Archive. Check your internet connection. Tap ✕ to try again",
            DownloadText.failureReason(UnknownHostException("files.orb.example"), "the Orb Archive")
        )
        assertEquals(
            "The Orb Archive stopped answering. Tap ✕ to try again",
            DownloadText.failureReason(SocketTimeoutException(), "the Orb Archive")
        )
        assertEquals(
            "This file is no longer on the Orb Archive. Tap ✕ to try again",
            DownloadText.failureReason(HttpStatusException(404), "the Orb Archive")
        )
        assertEquals(
            "The Orb Archive is having problems (error 503). Tap ✕ to try again",
            DownloadText.failureReason(HttpStatusException(503), "the Orb Archive")
        )
        assertEquals(
            "Couldn't save it to your folder. Tap ✕ to try again",
            DownloadText.failureReason(SaveToFolderException(IOException("disk full")), "the Orb Archive")
        )
        assertEquals(
            "The download stopped. Tap ✕ to try again",
            DownloadText.failureReason(IOException("unexpected end of stream"), "the Orb Archive")
        )
    }
}
