package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import org.junit.rules.TemporaryFolder
import org.junit.Rule
import kotlinx.coroutines.runBlocking

class RomScreenTest {
    private val mark3 = RomSpec("Mark3.rom", RomMatch.image(16_384, "x"), setOf(OrbModel.MARK_III), "MARK III", RomKind.MACHINE, bundled = true)
    private val valid = RomStatus(mark3, RomValidationState.VALID)
    private val missing = RomStatus(mark3, RomValidationState.MISSING)

    private val roms = object : RomSource, RomFiles {
        var have = false
        override var bundled = false
        override fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?) =
            if (have) emptyList() else listOf(missing)
        override fun statuses() = listOf(if (have) valid else missing)

        override var folder: String? = null
        val kept = mutableListOf<String>()
        override fun keep(folder: String) {
            kept += folder
            writable += folder
        }
        /** The folders the app may save in: those kept since it asked for that. */
        val writable = mutableSetOf<String>()
        override fun canSave(folder: String) = folder in writable
        val saved = mutableListOf<Pair<String, String>>()
        override suspend fun save(folder: String, name: String, file: File) {
            saved += folder to "$name: ${file.readText()}"
        }
        var readable = true
        val imports = mutableListOf<String>()
        override suspend fun importFolder(folder: String): List<RomStatus> {
            imports += folder
            if (!readable) error("can't be read")
            have = true
            return statuses()
        }
        override val directory: String get() = temp.root.path
    }
    private val romUi = ScreenPart.of(RomUi())
    /** Imports queued as the ViewModel would (in machine.exclusive), run when the test says. */
    private val queued = mutableListOf<suspend () -> Unit>()
    private val screen = RomScreen(romUi, roms, roms, OrbRoms.catalog, exclusive = { queued += it })

    @get:Rule val temp = TemporaryFolder()
    /** A support file ROM SETUP can GET, and what the site gives. */
    private val tool = RomSpec("tool.arc", RomMatch.image(4, "t"), setOf(OrbModel.MARK_III), "TOOL", RomKind.SUPPORT, download = RomDownload("tools.example", "https://tools.example/tool.arc"))
    /** What the site gives: the file's text, or a failure. */
    private var site: (String) -> RomDownloadResult = { RomDownloadResult.Done }
    private val fetched = mutableListOf<String>()
    /** What the site sends as it comes in, and what the row showed at each step. */
    private var pieces: List<RomDownloadProgress> = emptyList()
    private val rowShowed = mutableListOf<RomFetching?>()
    /** A second support file, as a family may need two for one kind of game. */
    private val table = RomSpec("table.arc", RomMatch.image(4, "u"), setOf(OrbModel.MARK_III), "TABLE", RomKind.SUPPORT, download = RomDownload("tables.example", "https://tables.example/table.arc"))
    private val getting = RomScreen(romUi, roms, roms, RomCatalog(OrbRoms.catalog.specs + tool + table), exclusive = { queued += it }, downloads = { download, into, progress ->
        fetched += download.url
        rowShowed += romUi.current.fetching
        pieces.forEach { progress(it); rowShowed += romUi.current.fetching }
        site(download.url).also { if (it == RomDownloadResult.Done) into.writeText("from ${download.url}") }
    })

    private fun runQueued() = runBlocking { queued.forEach { it() }; queued.clear() }

    @Test
    fun aPickedFolderIsKeptThenImported() {
        screen.folderPicked("content://tree/ROMs")
        assertEquals(listOf("content://tree/ROMs"), roms.kept)
        runQueued()
        assertEquals(listOf("content://tree/ROMs"), roms.imports)
        assertEquals("content://tree/ROMs", roms.folder)
    }

    @Test
    fun aChosenFolderIsImportedAndKept() {
        screen.importFolder("content://tree/ROMs")
        assertTrue("busy before the import runs", romUi.current.busy)
        runQueued()
        assertEquals("content://tree/ROMs", roms.folder)
        assertEquals("content://tree/ROMs", romUi.current.folder)
        assertEquals(listOf(valid), romUi.current.statuses)
        assertFalse(romUi.current.busy)
        assertNull(romUi.current.message)
    }

    @Test
    fun aFolderThatCantBeReadIsNotKept() {
        roms.readable = false
        screen.importFolder("content://tree/Gone")
        runQueued()
        assertNull(roms.folder)
        assertEquals("ROM import failed: can't be read", romUi.current.message)
        assertEquals(listOf(missing), romUi.current.statuses)
        assertFalse(romUi.current.busy)
    }

    @Test
    fun beforeABootTheKeptFolderIsRescanned() = runBlocking {
        romUi.update { it.copy(folder = "content://tree/ROMs", message = "old news") }
        val check = screen.beforeBoot(OrbModel.MARK_III_PLUS, withMedia = emptySet())
        assertTrue(check.canBoot)
        assertEquals(listOf("content://tree/ROMs"), roms.imports)
        assertEquals(listOf(valid), romUi.current.statuses)
        assertNull(romUi.current.message)
        assertFalse(romUi.current.busy)
    }

    @Test
    fun aRescanThatFailsWithoutEnoughRomsOpensTheRomScreen() = runBlocking {
        romUi.update { it.copy(folder = "content://tree/ROMs") }
        roms.readable = false
        val check = screen.beforeBoot(OrbModel.MARK_III_PLUS, withMedia = emptySet())
        assertFalse(check.canBoot)
        assertTrue(romUi.current.showSetup)
        assertEquals("Could not rescan the ROM folder: can't be read", romUi.current.message)
    }

    @Test
    fun atStartTheRomScreenOpensOnlyWhenRomsAreMissing() {
        roms.have = true
        screen.showIfMissing(OrbModel.MARK_III_PLUS)
        assertFalse(romUi.current.showSetup)
        roms.have = false
        screen.showIfMissing(OrbModel.MARK_III_PLUS)
        assertTrue(romUi.current.showSetup)
        assertEquals("ROM setup is required before this model can boot.", romUi.current.message)
        screen.dismiss()
        assertFalse(romUi.current.showSetup)
    }

    @Test
    fun bundledRomsNeedNoFolderButTheGrandStillReadsOne() {
        roms.bundled = true
        assertNull(screen.directoryFor(OrbModel.DEFAULT))
        assertEquals(temp.root.path, screen.directoryFor(OrbModel.GRAND))
        assertTrue(screen.missing(OrbModel.MARK_III_PLUS, withMedia = setOf(HD)).isEmpty())
    }

    @Test
    fun getIsOfferedOnlyWithSomethingToFetchWith() {
        val withoutDownloads = ScreenPart.of(RomUi())
        RomScreen(withoutDownloads, roms, roms, OrbRoms.catalog, exclusive = {})
        assertFalse("nothing to fetch with: no GET", withoutDownloads.current.canGet)
        getting
        assertTrue(romUi.current.canGet)
    }

    @Test
    fun getFetchesTheFileIntoTheRomFolderThenReadsTheFolderAgain() {
        roms.writable += "content://tree/ROMs"
        getting.importFolder("content://tree/ROMs")
        runQueued()
        getting.get(tool)
        assertTrue("busy while it fetches", romUi.current.busy)
        runQueued()
        assertEquals(listOf("https://tools.example/tool.arc"), fetched)
        assertEquals("saved in the ROM folder under its own name", listOf("content://tree/ROMs" to "tool.arc: from https://tools.example/tool.arc"), roms.saved)
        assertEquals("then the folder read again, as though put there", listOf("content://tree/ROMs", "content://tree/ROMs"), roms.imports)
        assertEquals("tool.arc is in your ROM folder.", romUi.current.message)
        assertFalse(romUi.current.busy)
        assertEquals("the fetched copy isn't kept", emptyList<String>(), temp.root.list()!!.toList())
    }

    @Test
    fun withoutLeaveToSaveGetAsksForTheFolderAgainThenGoesOn() {
        getting.importFolder("content://tree/ROMs")
        runQueued()
        getting.get(tool)
        assertEquals("the screen asks for the folder for it", listOf("tool.arc"), romUi.current.waitingForFolder)
        assertNull("the screen's dialog says why, not a line under it", romUi.current.message)
        assertEquals(emptyList<String>(), fetched)
        getting.folderPicked("content://tree/ROMs")
        assertEquals(emptyList<String>(), romUi.current.waitingForFolder)
        runQueued()
        assertEquals(listOf("content://tree/ROMs"), roms.kept)
        assertEquals(listOf("content://tree/ROMs" to "tool.arc: from https://tools.example/tool.arc"), roms.saved)
    }

    @Test
    fun aCancelledPickerFetchesNothing() {
        getting.importFolder("content://tree/ROMs")
        runQueued()
        getting.get(tool)
        getting.folderPickCancelled()
        assertEquals(emptyList<String>(), romUi.current.waitingForFolder)
        runQueued()
        assertEquals(emptyList<String>(), fetched)
    }

    @Test
    fun withoutARomFolderGetAsksForOneFirst() {
        getting.get(tool)
        assertEquals("Choose your ROM folder first. tool.arc will be saved there.", romUi.current.message)
        assertTrue(queued.isEmpty())
    }

    @Test
    fun aFailedFetchSaysWhyAndSavesNothing() {
        roms.writable += "content://tree/ROMs"
        getting.importFolder("content://tree/ROMs")
        runQueued()
        site = { RomDownloadResult.Failed("Tools.example is having problems (error 503)") }
        getting.get(tool)
        runQueued()
        assertEquals("Couldn't get tool.arc. Tools.example is having problems (error 503).", romUi.current.message)
        assertEquals(emptyList<Pair<String, String>>(), roms.saved)
        assertFalse(romUi.current.busy)
    }

    @Test
    fun theRowShowsTheDownloadComingInAWholePercentAtATime() {
        roms.writable += "content://tree/ROMs"
        getting.importFolder("content://tree/ROMs")
        runQueued()
        pieces = listOf(RomDownloadProgress(10, 1000), RomDownloadProgress(14, 1000), RomDownloadProgress(500, 1000), RomDownloadProgress(1000, 1000))
        getting.get(tool)
        runQueued()
        assertEquals(
            "from nothing, each new percent, not each piece",
            listOf(0L, 10L, 10L, 500L, 1000L),
            rowShowed.map { it!!.progress.bytes }
        )
        assertEquals("the row it's for", setOf("tool.arc"), rowShowed.map { it!!.name }.toSet())
        assertNull("gone once it's in", romUi.current.fetching)
    }

    @Test
    fun aStartsMissingFilesAreTheMessagesAndOneGetFetchesThemAllInTurn() {
        roms.writable += "content://tree/ROMs"
        getting.importFolder("content://tree/ROMs")
        runQueued()
        getting.show("This game needs: tool.arc, table.arc", missing = listOf("tool.arc", "table.arc"))
        assertEquals("the screen scrolls to these and pulses them", listOf("tool.arc", "table.arc"), romUi.current.missing)
        getting.getMissing()
        runQueued()
        assertEquals("both, one after the other", listOf("https://tools.example/tool.arc", "https://tables.example/table.arc"), fetched)
        assertEquals(listOf("tool.arc", "table.arc"), roms.saved.map { it.second.substringBefore(':') })
        assertEquals("tool.arc and table.arc are in your ROM folder.", romUi.current.message)
        assertNull(romUi.current.fetching)
    }

    @Test
    fun oneGetStopsAtAFailureAndSaysWhich() {
        roms.writable += "content://tree/ROMs"
        getting.importFolder("content://tree/ROMs")
        runQueued()
        getting.show("needs", missing = listOf("tool.arc", "table.arc"))
        site = { url -> if ("tools" in url) RomDownloadResult.Failed("Tools.example stopped answering") else RomDownloadResult.Done }
        getting.getMissing()
        runQueued()
        assertEquals("the second isn't tried", listOf("https://tools.example/tool.arc"), fetched)
        assertEquals("Couldn't get tool.arc. Tools.example stopped answering.", romUi.current.message)
    }

    @Test
    fun anyOtherMessageIsAboutNoMissingFiles() {
        getting.show("missing", missing = listOf("tool.arc"))
        getting.show("Something else")
        assertEquals(emptyList<String>(), romUi.current.missing)
    }
}

