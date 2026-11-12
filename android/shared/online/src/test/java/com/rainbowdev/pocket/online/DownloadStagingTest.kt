package com.rainbowdev.pocket.online

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadStagingTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun clearingDeletesOnlyWhatDownloadsLeft() {
        val cache = tmp.newFolder("cache")
        val staging = DownloadStaging(cache)
        staging.newFile("https://orb.example/A.dsk").writeText("a")
        staging.newFile("https://orb.example/B.dsk").writeText("b")
        cache.resolve("thumbnail.jpg").writeText("app's own")
        staging.clear()
        assertEquals(listOf("thumbnail.jpg"), cache.list()!!.toList())
    }
}
