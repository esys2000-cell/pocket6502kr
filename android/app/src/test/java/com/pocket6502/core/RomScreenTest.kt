package com.pocket6502.core

import com.pocket6502.roms.RomKind
import com.pocket6502.roms.RomSpec
import com.pocket6502.roms.RomStatus
import com.pocket6502.roms.RomValidationState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RomScreenTest {
    private val apple2e = RomSpec("Apple2e.rom", 16_384, "x", setOf(AppleModel.IIE_ORIGINAL), "IIe ORIGINAL", RomKind.MACHINE, bundled = true)
    private val valid = RomStatus(apple2e, RomValidationState.VALID)
    private val missing = RomStatus(apple2e, RomValidationState.MISSING)

    private val roms = object : RomSource, RomFiles {
        var have = false
        override var bundled = false
        override fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?) =
            if (have) emptyList() else listOf(missing)
        override fun statuses() = listOf(if (have) valid else missing)

        override var folder: String? = null
        val keptReadable = mutableListOf<String>()
        override fun keepReadable(folder: String) {
            keptReadable += folder
        }
        var readable = true
        val imports = mutableListOf<String>()
        override suspend fun importFolder(folder: String): List<RomStatus> {
            imports += folder
            if (!readable) error("can't be read")
            have = true
            return statuses()
        }
        override val directory = "/data/roms"
    }
    private val ui = UiFeedback(appleUiState())
    /** Imports queued as the ViewModel would (in machine.exclusive), run when the test says. */
    private val queued = mutableListOf<suspend () -> Unit>()
    private val screen = RomScreen(ui, roms, roms, AppleRoms.catalog, exclusive = { queued += it })

    private fun runQueued() = runBlocking { queued.forEach { it() }; queued.clear() }

    @Test
    fun aPickedFolderIsKeptReadableThenImported() {
        screen.folderPicked("content://tree/ROMs")
        assertEquals(listOf("content://tree/ROMs"), roms.keptReadable)
        runQueued()
        assertEquals(listOf("content://tree/ROMs"), roms.imports)
        assertEquals("content://tree/ROMs", roms.folder)
    }

    @Test
    fun aChosenFolderIsImportedAndKept() {
        screen.importFolder("content://tree/ROMs")
        assertTrue("busy before the import runs", ui.current.romSetupBusy)
        runQueued()
        assertEquals("content://tree/ROMs", roms.folder)
        assertEquals("content://tree/ROMs", ui.current.romFolder)
        assertEquals(listOf(valid), ui.current.romStatuses)
        assertFalse(ui.current.romSetupBusy)
        assertNull(ui.current.romSetupMessage)
    }

    @Test
    fun aFolderThatCantBeReadIsNotKept() {
        roms.readable = false
        screen.importFolder("content://tree/Gone")
        runQueued()
        assertNull(roms.folder)
        assertEquals("ROM import failed: can't be read", ui.current.romSetupMessage)
        assertEquals(listOf(missing), ui.current.romStatuses)
        assertFalse(ui.current.romSetupBusy)
    }

    @Test
    fun beforeABootTheKeptFolderIsRescanned() = runBlocking {
        ui.update { it.copy(romFolder = "content://tree/ROMs", romSetupMessage = "old news") }
        val check = screen.beforeBoot(AppleModel.IIE_ENHANCED, withMedia = emptySet())
        assertTrue(check.canBoot)
        assertEquals(listOf("content://tree/ROMs"), roms.imports)
        assertEquals(listOf(valid), ui.current.romStatuses)
        assertNull(ui.current.romSetupMessage)
        assertFalse(ui.current.romSetupBusy)
    }

    @Test
    fun aRescanThatFailsWithoutEnoughRomsOpensTheRomScreen() = runBlocking {
        ui.update { it.copy(romFolder = "content://tree/ROMs") }
        roms.readable = false
        val check = screen.beforeBoot(AppleModel.IIE_ENHANCED, withMedia = emptySet())
        assertFalse(check.canBoot)
        assertTrue(ui.current.showRomSetup)
        assertEquals("Could not rescan the ROM folder: can't be read", ui.current.romSetupMessage)
    }

    @Test
    fun atStartTheRomScreenOpensOnlyWhenRomsAreMissing() {
        roms.have = true
        screen.showIfMissing(AppleModel.IIE_ENHANCED)
        assertFalse(ui.current.showRomSetup)
        roms.have = false
        screen.showIfMissing(AppleModel.IIE_ENHANCED)
        assertTrue(ui.current.showRomSetup)
        assertEquals("ROM setup is required before this model can boot.", ui.current.romSetupMessage)
        screen.dismiss()
        assertFalse(ui.current.showRomSetup)
    }

    @Test
    fun bundledRomsNeedNoFolderButTheIigsStillReadsOne() {
        roms.bundled = true
        assertNull(screen.directoryFor(AppleModel.DEFAULT))
        assertEquals("/data/roms", screen.directoryFor(AppleModel.IIGS))
        assertTrue(screen.missing(AppleModel.IIE_ENHANCED, withMedia = setOf(HD)).isEmpty())
    }
}
