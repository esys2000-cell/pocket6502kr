package com.pocket6502

import com.rainbowdev.pocket.online.HttpStatusException
import com.rainbowdev.pocket.online.OnlineFetch
import com.rainbowdev.pocket.roms.RomDownload
import com.rainbowdev.pocket.roms.RomDownloadResult
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.UnknownHostException
import java.util.concurrent.Executors

/** GET's downloads ([OnlineRomDownloads]): off the caller's thread, and a failure in words, never a bare exception. */
class OnlineRomDownloadsTest {
    @get:Rule val temp = TemporaryFolder()

    private val tool = RomDownload("tools.example", "https://tools.example/tool.arc")
    private val io = Executors.newSingleThreadExecutor { Thread(it, "io") }.asCoroutineDispatcher()

    @Test
    fun theFileIsFetchedOnTheIoThreadNotTheCallers() {
        var fetchedOn: String? = null
        val downloads = OnlineRomDownloads(OnlineFetch { url, into, _ -> fetchedOn = Thread.currentThread().name; into.writeText(url) }, io)
        val into = temp.newFile()
        val result = runBlocking { downloads.download(tool, into) }
        assertEquals(RomDownloadResult.Done, result)
        assertEquals("https://tools.example/tool.arc", into.readText())
        // Coroutine debugging adds " @coroutine#n" to a thread's name.
        assertEquals("the blocking fetch waits on io", "io", fetchedOn?.substringBefore(" @"))
    }

    @Test
    fun aFailureIsSaidInTheLibrariesWordsAndLeavesNoFile() {
        val into = temp.newFile()
        val offline = OnlineRomDownloads(OnlineFetch { _, file, _ -> file.writeText("part"); throw UnknownHostException(null) }, io)
        assertEquals(
            RomDownloadResult.Failed("No connection to tools.example. Check your internet connection"),
            runBlocking { offline.download(tool, into) }
        )
        assertFalse("nothing half-fetched left", into.exists())
        val gone = OnlineRomDownloads(OnlineFetch { _, _, _ -> throw HttpStatusException(404) }, io)
        assertEquals(RomDownloadResult.Failed("This file is no longer on tools.example"), runBlocking { gone.download(tool, temp.newFile()) })
    }

    @Test
    fun anErrorWithNoMessageStillSaysSomething() {
        val broken = OnlineRomDownloads(OnlineFetch { _, _, _ -> throw IllegalStateException() }, io)
        assertEquals(RomDownloadResult.Failed("The download stopped"), runBlocking { broken.download(tool, temp.newFile()) })
    }
}
