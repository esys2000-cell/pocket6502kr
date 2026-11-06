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
        assertNull(AsimovDownloadText.savedLines(SavedDownload.AsItIs, "game.dsk"))
    }

    @Test
    fun anUnpackedZipSaysHowManyDisks() {
        assertEquals("UNPACKING", AsimovDownloadText.label(DownloadState.Unpacking, now))
        assertTrue(DownloadState.Unpacking.active)
        val two = SavedDownload.Unpacked(listOf(UnpackedDisk("game_d1.dsk"), UnpackedDisk("game_d2.dsk", kept = true)))
        assertEquals("2 DISKS", AsimovDownloadText.label(DownloadState.Complete(two), now))
        val one = SavedDownload.Unpacked(listOf(UnpackedDisk("a.dsk")))
        assertEquals("1 DISK", AsimovDownloadText.label(DownloadState.Complete(one), now))
        assertEquals(
            SavedLines("Unpacked into your folder:", listOf("d1.dsk", "d2.dsk (kept yours)")),
            AsimovDownloadText.savedLines(two, "game.zip")
        )
    }

    @Test
    fun aZipWithNoDisksSaysSoAndWhatItHolds() {
        val music = SavedDownload.ZipWithoutDisks(listOf("01 Alien Mind.mp3"))
        assertEquals("ZIP KEPT", AsimovDownloadText.label(DownloadState.Complete(music), now))
        assertEquals(
            SavedLines("No disks inside. Saved as it is; it holds:", listOf("01 Alien Mind.mp3")),
            AsimovDownloadText.savedLines(music, "Alien_Mind_(Apple_IIGS).zip")
        )
        assertEquals(
            SavedLines("No disks inside. Saved as it is", emptyList()),
            AsimovDownloadText.savedLines(SavedDownload.ZipWithoutDisks(emptyList()), "empty.zip")
        )
    }

    @Test
    fun aShrinkItArchiveIsNamedAsOneTheAppCantOpen() {
        // Asimov's gs/games/adventure/Shipwrecked.zip.
        val shipwrecked = SavedDownload.ZipWithoutDisks(listOf("Shipwrecked.SHK", "readme.txt"))
        assertEquals(
            SavedLines(
                "No disks the app can use. Saved as it is; it holds:",
                listOf("Shipwrecked.SHK (ShrinkIt: can't be opened)", "readme.txt")
            ),
            AsimovDownloadText.savedLines(shipwrecked, "Shipwrecked.zip")
        )
    }

    @Test
    fun aLongListIsCutWithACountButNeverToSayOneMore() {
        val five = SavedDownload.ZipWithoutDisks((1..5).map { "track$it.mp3" })
        assertEquals(
            SavedLines("No disks inside. Saved as it is; it holds:", (1..5).map { "track$it.mp3" }),
            AsimovDownloadText.savedLines(five, "music.zip")
        )
        val seven = SavedDownload.ZipWithoutDisks((1..7).map { "track$it.mp3" })
        assertEquals(
            SavedLines("No disks inside. Saved as it is; it holds:", (1..4).map { "track$it.mp3" }, more = 3),
            AsimovDownloadText.savedLines(seven, "music.zip")
        )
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
