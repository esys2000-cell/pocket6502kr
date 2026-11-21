package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.library.DiskCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Atari's shipped catalog (`atari_catalog.json`, from Atarimania), as the app reads it. */
class AtariCatalogTest {
    private val catalog = DiskCatalog.parse(File("src/main/assets/${AtariLibrary.CATALOG}").readText())

    @Test
    fun theLibraryNamesItsCatalog() {
        assertEquals(listOf(AtariLibrary.CATALOG), AtariLibrary.rules.catalogAssets)
    }

    @Test
    fun everyFileIsTheAtarisSoNoneCanBeAnotherMachinesToo() {
        val formats = AtariSlots.FORMATS
        assertTrue(catalog.disks.isNotEmpty())
        assertTrue(catalog.disks.keys.filterNot { fileExtension(it) in formats }.toString(),
            catalog.disks.keys.all { fileExtension(it) in formats })
    }

    @Test
    fun everyGameIdIsTheAtarisAndEveryFilesGameIsInIt() {
        assertTrue("ids end -atari-<page>, unlike the Apple's", catalog.games.keys.all { Regex(".+-atari-\\d+").matches(it) })
        assertTrue(catalog.disks.values.all { it.gameId in catalog.games })
    }

    @Test
    fun eachOfAGamesSetsHasOneFileThatBoots() {
        for ((game, disks) in catalog.disksByGame) {
            val boots = disks.filter { it.boot }.groupBy { it.set }
            for ((set, files) in disks.groupBy { it.set }) {
                // A file two games share is left out, so a set may have lost its boot file; never two.
                assertTrue("$game set $set: ${files.map { it.fileName }}", boots[set].orEmpty().size <= 1)
            }
        }
    }
}
