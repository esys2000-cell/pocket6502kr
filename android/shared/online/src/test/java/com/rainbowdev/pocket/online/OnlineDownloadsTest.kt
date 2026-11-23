package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.library.DownloadSaved
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.FakeDiskFolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class OnlineDownloadsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val folder = FakeDiskFolder()
    private val top = DiskPlace.root(folder)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private var now = 1000L

    /**
     * The site's files by URL, fetched a byte each 100 ms. A URL in [held]
     * waits after connecting until it's completed; one in [failing] throws.
     */
    private val site = mutableMapOf<String, ByteArray>()
    private val held = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val failing = mutableMapOf<String, Exception>()
    /** What a row showed after each report of its progress. */
    private val shown = mutableListOf<DownloadState?>()
    private val fetch = OnlineFetch { url, into, progress ->
        failing[url]?.let { throw it }
        val bytes = site.getValue(url)
        progress(0, bytes.size.toLong())
        shown += downloads.states[url]
        held[url]?.await()
        for (read in 1..bytes.size) {
            now += 100
            progress(read.toLong(), bytes.size.toLong())
            shown += downloads.states[url]
        }
        into.writeBytes(bytes)
    }
    private val staging by lazy { tmp.newFolder("cache") }
    /** What each finished download told the library it saved. */
    private val saves = mutableListOf<DownloadSaved>()

    private val downloads: OnlineDownloads by lazy {
        OnlineDownloads(
            "the Orb site", fetch, DownloadSaver(ORB_MEDIA), DownloadStaging(staging), scope, { now },
            io = Dispatchers.Unconfined, main = Dispatchers.Unconfined
        )
    }

    @After
    fun tearDown() = scope.cancel()

    private fun file(name: String, bytes: ByteArray = byteArrayOf(1)): OnlineEntry.File =
        OnlineEntry.File(name, "https://orb.example/$name").also { site[it.url] = bytes }

    private fun request(entry: OnlineEntry.File) = downloads.request(entry, top) { saves += it }

    private fun zipOf(vararg names: String): ByteArray = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { out ->
            for (name in names) {
                out.putNextEntry(ZipEntry(name))
                out.write(byteArrayOf(7))
                out.closeEntry()
            }
        }
    }.toByteArray()

    @Test
    fun aDownloadIsSavedIntoTheFolderAndItsRowCompletes() {
        val karateka = file("Karateka.dsk", byteArrayOf(1, 2))
        request(karateka)
        assertEquals(DownloadState.Complete(SavedDownload.AsItIs), downloads.states[karateka.url])
        assertArrayEquals(byteArrayOf(1, 2), folder.bytes("Karateka.dsk"))
        assertEquals("the library hears what was saved, and where", listOf(DownloadSaved(top, listOf("Karateka.dsk"))), saves)
        assertTrue("the staged file is gone", staging.listFiles()!!.isEmpty())
    }

    @Test
    fun aFileAlreadyInTheFolderIsReplacedOnlyWhenConfirmed() {
        folder.add("Karateka.dsk")
        val karateka = file("Karateka.dsk", byteArrayOf(5))
        request(karateka)
        assertEquals(karateka, downloads.pendingReplace?.entry)
        assertNull(downloads.states[karateka.url])
        downloads.confirmReplace()
        assertArrayEquals(byteArrayOf(5), folder.bytes("Karateka.dsk"))
        assertEquals(setOf("Karateka.dsk"), folder.paths)
    }

    @Test
    fun aZipsDisksInTheFolderAreAskedAboutAndKeptWhenSkipped() {
        folder.add("Side B.dsk")
        val game = file("Game.zip", zipOf("Side A.dsk", "Side B.dsk"))
        request(game)
        assertEquals(listOf("Side B.dsk"), downloads.pendingClash?.names)
        downloads.answerClash(ClashChoice.SKIP)
        assertEquals(
            DownloadState.Complete(SavedDownload.Unpacked(listOf(UnpackedDisk("Side A.dsk"), UnpackedDisk("Side B.dsk", kept = true)))),
            downloads.states[game.url]
        )
        assertArrayEquals(ByteArray(0), folder.bytes("Side B.dsk"))
        assertEquals("the kept disk was the user's already, not this download's",
            listOf(DownloadSaved(top, listOf("Side A.dsk"))), saves)
    }

    @Test
    fun aZipsDisksAreToldToTheLibraryAsOneDownload() {
        request(file("Game.zip", zipOf("Side A.dsk", "Side B.dsk", "notes.txt")))
        assertEquals("its disks, as saved; the notes weren't",
            listOf(DownloadSaved(top, listOf("Side A.dsk", "Side B.dsk"))), saves)
    }

    @Test
    fun aFailedDownloadSaysWhyOnItsRow() {
        val gone = file("Gone.dsk")
        failing[gone.url] = HttpStatusException(404)
        request(gone)
        assertEquals(
            DownloadState.Failed("This file is no longer on the Orb site. Tap ✕ to try again"),
            downloads.states[gone.url]
        )
        assertTrue("nothing was saved, so the library hears nothing", saves.isEmpty())
    }

    @Test
    fun closingTheBrowserStopsRunningDownloadsAndForgetsFinishedOnes() {
        val done = file("Done.dsk")
        request(done)
        val slow = file("Slow.dsk")
        held[slow.url] = CompletableDeferred()
        request(slow)
        assertTrue(downloads.states[slow.url] is DownloadState.InProgress)

        downloads.close()
        held.getValue(slow.url).complete(Unit)

        assertTrue("reopened, every row shows ⬇ again: ${downloads.states}", downloads.states.isEmpty())
        assertEquals("the finished download stays saved; the stopped one saved nothing", setOf("Done.dsk"), folder.paths)
        assertEquals("the stopped one tells the library nothing", listOf(DownloadSaved(top, listOf("Done.dsk"))), saves)
        val again = file("Again.dsk")
        request(again)
        assertTrue("downloads start again after", downloads.states[again.url] is DownloadState.Complete)
    }

    @Test
    fun closingTheBrowserDropsAReplaceQuestionNotAnswered() {
        folder.add("Karateka.dsk")
        request(file("Karateka.dsk"))
        assertTrue("REPLACE DISK FILE? is asked", downloads.pendingReplace != null)

        downloads.close()

        assertNull("reopened, the browser doesn't ask again about a tap from before", downloads.pendingReplace)
    }

    @Test
    fun atMostThreeRunAtOnceAndTheRestWait() {
        val files = (1..4).map { n -> file("Disk$n.dsk").also { held[it.url] = CompletableDeferred() } }
        files.forEach(::request)
        assertEquals(listOf(true, true, true, false), files.map { downloads.states[it.url] is DownloadState.InProgress })
        assertEquals(DownloadState.Queued, downloads.states[files[3].url])
        held.getValue(files[0].url).complete(Unit)
        assertTrue(downloads.states[files[3].url] is DownloadState.InProgress)
    }

    @Test
    fun progressShowsAtTheStartThenAtMostFourTimesASecond() {
        request(file("Big.dsk", ByteArray(4)))
        val start = DownloadState.InProgress(0f, 0, 1000)
        val at300 = DownloadState.InProgress(0.75f, 3, 1300)
        assertEquals(listOf(start, start, start, at300, at300), shown)
    }
}
