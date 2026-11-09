package com.rainbowdev.pocket.roms

import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleRoms
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.HD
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
    private val romUi = ScreenPart.of(RomUi())
    /** Imports queued as the ViewModel would (in machine.exclusive), run when the test says. */
    private val queued = mutableListOf<suspend () -> Unit>()
    private val screen = RomScreen(romUi, roms, roms, AppleRoms.catalog, exclusive = { queued += it })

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
        val check = screen.beforeBoot(AppleModel.IIE_ENHANCED, withMedia = emptySet())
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
        val check = screen.beforeBoot(AppleModel.IIE_ENHANCED, withMedia = emptySet())
        assertFalse(check.canBoot)
        assertTrue(romUi.current.showSetup)
        assertEquals("Could not rescan the ROM folder: can't be read", romUi.current.message)
    }

    @Test
    fun atStartTheRomScreenOpensOnlyWhenRomsAreMissing() {
        roms.have = true
        screen.showIfMissing(AppleModel.IIE_ENHANCED)
        assertFalse(romUi.current.showSetup)
        roms.have = false
        screen.showIfMissing(AppleModel.IIE_ENHANCED)
        assertTrue(romUi.current.showSetup)
        assertEquals("ROM setup is required before this model can boot.", romUi.current.message)
        screen.dismiss()
        assertFalse(romUi.current.showSetup)
    }

    @Test
    fun bundledRomsNeedNoFolderButTheIigsStillReadsOne() {
        roms.bundled = true
        assertNull(screen.directoryFor(AppleModel.DEFAULT))
        assertEquals("/data/roms", screen.directoryFor(AppleModel.IIGS))
        assertTrue(screen.missing(AppleModel.IIE_ENHANCED, withMedia = setOf(HD)).isEmpty())
    }
}
