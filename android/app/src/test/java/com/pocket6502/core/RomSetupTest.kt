package com.pocket6502.core

import com.pocket6502.roms.RomFolderEmptyException
import com.pocket6502.roms.RomSpec
import com.pocket6502.roms.RomStatus
import com.pocket6502.roms.RomValidationState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RomSetupTest {

    private val apple2e = RomSpec("Apple2e.rom", 16_384, "x")
    private val valid = RomStatus(apple2e, RomValidationState.VALID)
    private val missing = RomStatus(apple2e, RomValidationState.MISSING)

    private class FakeSource(var have: Boolean, override val bundled: Boolean = false) : RomSource {
        val status get() = RomStatus(RomSpec("Apple2e.rom", 16_384, "x"),
            if (have) RomValidationState.VALID else RomValidationState.MISSING)
        override fun missingFor(modelId: Int, hardDisk: Boolean, iigsRom: com.pocket6502.roms.IigsRom?) =
            if (have) emptyList() else listOf(status)
        override fun statuses() = listOf(status)
    }

    @Test
    fun bundledRomsNeedNothing() = runBlocking {
        val check = RomSetup(FakeSource(have = false, bundled = true)).beforeBoot(3, false) { error("not read") }
        assertEquals(RomSetup.BootCheck(canBoot = true), check)
        assertTrue(RomSetup(FakeSource(false, bundled = true)).missingFor(3, true).isEmpty())
    }

    @Test
    fun withNoFolderChosenTheListIsJustRefreshed() = runBlocking {
        val check = RomSetup(FakeSource(have = true)).beforeBoot(3, false, null)
        assertTrue(check.canBoot)
        assertEquals(listOf(valid), check.statuses)
        assertFalse(check.clearMessage)
    }

    @Test
    fun aGoodRescanShowsTheNewListAndClearsTheMessage() = runBlocking {
        val check = RomSetup(FakeSource(have = false)).beforeBoot(3, false) { listOf(valid) }
        assertEquals(RomSetup.BootCheck(canBoot = true, statuses = listOf(valid), clearMessage = true), check)
    }

    @Test
    fun anUnreadableFolderFallsBackToTheRomsCopiedEarlier() = runBlocking {
        val check = RomSetup(FakeSource(have = true)).beforeBoot(3, false) { throw SecurityException("no access") }
        assertTrue(check.canBoot)
        assertTrue(check.warning!!.startsWith("Your ROM folder can't be opened."))
        assertNull(check.showSetup)
    }

    @Test
    fun anEmptyFolderSaysSo() = runBlocking {
        val check = RomSetup(FakeSource(have = true)).beforeBoot(3, false) { throw RomFolderEmptyException() }
        assertTrue(check.warning!!.startsWith("Your ROM folder has no ROM files in it."))
    }

    @Test
    fun anUnreadableFolderWithoutEnoughRomsBlocksTheBoot() = runBlocking {
        val check = RomSetup(FakeSource(have = false)).beforeBoot(3, false) { throw SecurityException("no access") }
        assertFalse(check.canBoot)
        assertEquals("Could not rescan the ROM folder: no access", check.showSetup)
        assertEquals(listOf(missing), check.statuses)
    }

    @Test
    fun missingMessageNamesEachRom() {
        assertEquals("Missing required ROMs: Apple2e.rom, Apple2e.rom",
            RomSetup.missingMessage("Missing required ROMs: ", listOf(missing, missing)))
    }
}
