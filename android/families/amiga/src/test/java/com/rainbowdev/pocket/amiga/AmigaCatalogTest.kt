package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.library.DiskCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Amiga's shipped catalog (`amiga_catalog.json`, from WHDownload and Amiga 500 Archive), as the app reads it. */
class AmigaCatalogTest {
    private val catalog = DiskCatalog.parse(File("src/main/assets/${AmigaLibrary.CATALOG}").readText())

    @Test
    fun theLibraryNamesItsCatalog() {
        assertEquals(listOf(AmigaLibrary.CATALOG), AmigaLibrary.rules.catalogAssets)
    }

    @Test
    fun everyFileIsTheAmigasSoNoneCanBeAnotherMachinesToo() {
        assertTrue(catalog.disks.isNotEmpty())
        val others = catalog.disks.keys.filterNot { fileExtension(it) in AmigaSlots.FORMATS }
        assertTrue(others.take(5).toString(), others.isEmpty())
    }

    @Test
    fun everyGameIdIsTheAmigasAndEveryFilesGameIsInIt() {
        assertTrue("ids end -amiga-whd or -amiga-adf, unlike other families'", catalog.games.keys.all { Regex(".+-amiga-(whd|adf)(-\\d+)?").matches(it) })
        assertTrue(catalog.disks.values.all { it.gameId in catalog.games })
    }

    @Test
    fun aWhdloadGameIsTheA1200sAndAFloppyGameTheA500s() {
        val (whdload, floppy) = catalog.disks.values.partition { fileExtension(it.fileName) in AmigaSlots.WHDLOAD_GAMES }
        assertTrue(whdload.all { it.gameId.contains("-amiga-whd") && AmigaLibrary.rules.gamesGroupFor(it.fileName) == AmigaModel.A1200_GROUP })
        assertTrue(floppy.all { it.gameId.contains("-amiga-adf") && AmigaLibrary.rules.gamesGroupFor(it.fileName) == AmigaModel.A500_GROUP })
    }

    @Test
    fun eachOfAGamesSetsHasOneFileThatBoots() {
        for ((game, disks) in catalog.disksByGame) {
            for ((set, files) in disks.groupBy { it.set }) {
                assertEquals("$game set $set: ${files.map { it.fileName }}", 1, files.count { it.boot })
            }
        }
    }
}
