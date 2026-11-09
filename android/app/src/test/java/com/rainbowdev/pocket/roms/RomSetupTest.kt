package com.rainbowdev.pocket.roms

import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleRoms
import com.pocket6502.core.IigsRom
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.HD
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RomSetupTest {

    private val valid = RomStatus(APPLE2E, RomValidationState.VALID)
    private val missing = RomStatus(APPLE2E, RomValidationState.MISSING)

    /** A source with one ROM, [spec]: there when [have]. */
    private class FakeSource(var have: Boolean, override val bundled: Boolean = false, val spec: RomSpec = APPLE2E) : RomSource {
        val status get() = RomStatus(spec, if (have) RomValidationState.VALID else RomValidationState.MISSING)
        override fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?) =
            if (have) emptyList() else listOf(status)
        override fun statuses() = listOf(status)
    }

    @Test
    fun bundledRomsNeedNothing() = runBlocking {
        val check = RomSetup(FakeSource(have = false, bundled = true), AppleRoms.catalog).beforeBoot(AppleModel.IIE_ENHANCED, emptySet()) { error("not read") }
        assertEquals(RomSetup.BootCheck(canBoot = true), check)
        assertTrue(RomSetup(FakeSource(false, bundled = true), AppleRoms.catalog).missingFor(AppleModel.IIE_ENHANCED, setOf(HD)).isEmpty())
    }

    /** The IIgs ROMs are never bundled: KEGS reads them from the ROM folder in every build. */
    @Test
    fun aBundledBuildStillChecksTheIigsRoms() = runBlocking {
        val iigsRom = RomSpec("AppleIIgs_ROM01.rom", 131_072, "x", setOf(AppleModel.IIGS), "APPLE IIgs · ROM 01", RomKind.MACHINE, choice = IigsRom.ROM_01)
        val source = FakeSource(have = false, bundled = true, spec = iigsRom)
        val iigs = AppleModel.IIGS
        assertEquals(listOf(RomStatus(iigsRom, RomValidationState.MISSING)), RomSetup(source, AppleRoms.catalog).missingFor(iigs, emptySet()))
        var rescanned = false
        RomSetup(source, AppleRoms.catalog).beforeBoot(iigs, emptySet()) { rescanned = true; listOf(source.status) }
        assertTrue("the ROM folder is read again", rescanned)
    }

    @Test
    fun withNoFolderChosenTheListIsJustRefreshed() = runBlocking {
        val check = RomSetup(FakeSource(have = true), AppleRoms.catalog).beforeBoot(AppleModel.IIE_ENHANCED, emptySet(), null)
        assertTrue(check.canBoot)
        assertEquals(listOf(valid), check.statuses)
        assertFalse(check.clearMessage)
    }

    @Test
    fun aGoodRescanShowsTheNewListAndClearsTheMessage() = runBlocking {
        val check = RomSetup(FakeSource(have = false), AppleRoms.catalog).beforeBoot(AppleModel.IIE_ENHANCED, emptySet()) { listOf(valid) }
        assertEquals(RomSetup.BootCheck(canBoot = true, statuses = listOf(valid), clearMessage = true), check)
    }

    @Test
    fun anUnreadableFolderFallsBackToTheRomsCopiedEarlier() = runBlocking {
        val check = RomSetup(FakeSource(have = true), AppleRoms.catalog).beforeBoot(AppleModel.IIE_ENHANCED, emptySet()) { throw SecurityException("no access") }
        assertTrue(check.canBoot)
        assertTrue(check.warning!!.startsWith("Your ROM folder can't be opened."))
        assertNull(check.showSetup)
    }

    @Test
    fun anEmptyFolderSaysSo() = runBlocking {
        val check = RomSetup(FakeSource(have = true), AppleRoms.catalog).beforeBoot(AppleModel.IIE_ENHANCED, emptySet()) { throw RomFolderEmptyException() }
        assertTrue(check.warning!!.startsWith("Your ROM folder has no ROM files in it."))
    }

    @Test
    fun anUnreadableFolderWithoutEnoughRomsBlocksTheBoot() = runBlocking {
        val check = RomSetup(FakeSource(have = false), AppleRoms.catalog).beforeBoot(AppleModel.IIE_ENHANCED, emptySet()) { throw SecurityException("no access") }
        assertFalse(check.canBoot)
        assertEquals("Could not rescan the ROM folder: no access", check.showSetup)
        assertEquals(listOf(missing), check.statuses)
    }

    @Test
    fun missingMessageNamesEachRom() {
        assertEquals("Missing required ROMs: Apple2e.rom, Apple2e.rom",
            RomSetup.missingMessage("Missing required ROMs: ", listOf(missing, missing)))
    }

    private companion object {
        val APPLE2E = RomSpec("Apple2e.rom", 16_384, "x", setOf(AppleModel.IIE_ORIGINAL), "IIe ORIGINAL", RomKind.MACHINE, bundled = true)
    }
}
