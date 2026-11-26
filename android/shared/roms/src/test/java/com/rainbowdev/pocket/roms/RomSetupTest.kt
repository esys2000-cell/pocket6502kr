package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking

class RomSetupTest {

    private val valid = RomStatus(MARK3, RomValidationState.VALID)
    private val missing = RomStatus(MARK3, RomValidationState.MISSING)

    /** A source with one ROM, [spec]: there when [have]. */
    private class FakeSource(var have: Boolean, override val bundled: Boolean = false, val spec: RomSpec = MARK3) : RomSource {
        val status get() = RomStatus(spec, if (have) RomValidationState.VALID else RomValidationState.MISSING)
        override fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?) =
            if (have) emptyList() else listOf(status)
        override fun statuses() = listOf(status)
    }

    @Test
    fun bundledRomsNeedNothing() = runBlocking {
        val check = RomSetup(FakeSource(have = false, bundled = true), OrbRoms.catalog).beforeBoot(OrbModel.MARK_III_PLUS, emptySet()) { error("not read") }
        assertEquals(RomSetup.BootCheck(canBoot = true), check)
        assertTrue(RomSetup(FakeSource(false, bundled = true), OrbRoms.catalog).missingFor(OrbModel.MARK_III_PLUS, setOf(HD)).isEmpty())
    }

    /** A ROM that isn't bundled is checked for even in a bundled build: the engine reads it from the ROM folder. */
    @Test
    fun aBundledBuildStillChecksTheGrandRoms() = runBlocking {
        val grandRom = RomSpec("Grand_A.rom", RomMatch.image(131_072, "x"), setOf(OrbModel.GRAND), "GRAND · ROM A", RomKind.MACHINE, choice = OrbRom.ROM_A)
        val source = FakeSource(have = false, bundled = true, spec = grandRom)
        val grand = OrbModel.GRAND
        assertEquals(listOf(RomStatus(grandRom, RomValidationState.MISSING)), RomSetup(source, OrbRoms.catalog).missingFor(grand, emptySet()))
        var rescanned = false
        RomSetup(source, OrbRoms.catalog).beforeBoot(grand, emptySet()) { rescanned = true; listOf(source.status) }
        assertTrue("the ROM folder is read again", rescanned)
    }

    @Test
    fun withNoFolderChosenTheListIsJustRefreshed() = runBlocking {
        val check = RomSetup(FakeSource(have = true), OrbRoms.catalog).beforeBoot(OrbModel.MARK_III_PLUS, emptySet(), null)
        assertTrue(check.canBoot)
        assertEquals(listOf(valid), check.statuses)
        assertFalse(check.clearMessage)
    }

    @Test
    fun aGoodRescanShowsTheNewListAndClearsTheMessage() = runBlocking {
        val check = RomSetup(FakeSource(have = false), OrbRoms.catalog).beforeBoot(OrbModel.MARK_III_PLUS, emptySet()) { listOf(valid) }
        assertEquals(RomSetup.BootCheck(canBoot = true, statuses = listOf(valid), clearMessage = true), check)
    }

    @Test
    fun anUnreadableFolderFallsBackToTheRomsCopiedEarlier() = runBlocking {
        val check = RomSetup(FakeSource(have = true), OrbRoms.catalog).beforeBoot(OrbModel.MARK_III_PLUS, emptySet()) { throw SecurityException("no access") }
        assertTrue(check.canBoot)
        assertTrue(check.warning!!.startsWith("Your ROM folder can't be opened."))
        assertNull(check.showSetup)
    }

    @Test
    fun anEmptyFolderSaysSo() = runBlocking {
        val check = RomSetup(FakeSource(have = true), OrbRoms.catalog).beforeBoot(OrbModel.MARK_III_PLUS, emptySet()) { throw RomFolderEmptyException() }
        assertTrue(check.warning!!.startsWith("Your ROM folder has no ROM files in it."))
    }

    @Test
    fun anUnreadableFolderWithoutEnoughRomsBlocksTheBoot() = runBlocking {
        val check = RomSetup(FakeSource(have = false), OrbRoms.catalog).beforeBoot(OrbModel.MARK_III_PLUS, emptySet()) { throw SecurityException("no access") }
        assertFalse(check.canBoot)
        assertEquals("Could not rescan the ROM folder: no access", check.showSetup)
        assertEquals(listOf(missing), check.statuses)
    }

    @Test
    fun missingMessageNamesEachRom() {
        assertEquals("Missing required ROMs: Mark3.rom, Mark3.rom",
            RomSetup.missingMessage("Missing required ROMs: ", listOf(missing, missing)))
    }

    private companion object {
        val MARK3 = RomSpec("Mark3.rom", RomMatch.image(16_384, "x"), setOf(OrbModel.MARK_III), "MARK III", RomKind.MACHINE, bundled = true)
    }
}
