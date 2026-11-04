package com.pocket6502.roms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RomCatalogIigsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val iigs = 4
    private fun spec(name: String) = requireNotNull(RomCatalog.find(name))

    @Test
    fun iigsNeedsOnlyItsOwnRomsNotAppleWinsDiskFirmware() {
        val names = RomCatalog.requiredFor(modelId = iigs, hardDisk = true).map(RomSpec::canonicalName)
        assertEquals(setOf(RomCatalog.IIGS_ROM03, RomCatalog.IIGS_ROM01), names.toSet())
    }

    @Test
    fun appleWinModelsDontNeedTheIigsRoms() {
        for (model in 0..3) {
            val names = RomCatalog.requiredFor(model, hardDisk = true).map(RomSpec::canonicalName)
            assertTrue(RomCatalog.IIGS_ROM03 !in names && RomCatalog.IIGS_ROM01 !in names)
        }
    }

    @Test
    fun withNoIigsRomBothAreReportedMissing() {
        val missing = RomCatalog.missingFor(temporaryFolder.root, iigs, hardDisk = false)
        assertEquals(setOf(RomCatalog.IIGS_ROM03, RomCatalog.IIGS_ROM01), missing.map { it.spec.canonicalName }.toSet())
    }

    @Test
    fun eitherIigsRomIsEnough() {
        for ((valid, other) in listOf(RomCatalog.IIGS_ROM01 to RomCatalog.IIGS_ROM03, RomCatalog.IIGS_ROM03 to RomCatalog.IIGS_ROM01)) {
            val checked = listOf(
                RomStatus(spec(valid), RomValidationState.VALID),
                RomStatus(spec(other), RomValidationState.MISSING)
            )
            assertEquals(emptyList<RomStatus>(), RomCatalog.missingAmong(checked))
        }
    }

    @Test
    fun aWrongIigsRomDoesntCountAsThere() {
        val checked = listOf(
            RomStatus(spec(RomCatalog.IIGS_ROM03), RomValidationState.INVALID_HASH),
            RomStatus(spec(RomCatalog.IIGS_ROM01), RomValidationState.MISSING)
        )
        assertEquals(2, RomCatalog.missingAmong(checked).size)
    }

    @Test
    fun ungroupedRomsAreStillEachRequired() {
        val disk2 = spec("DISK2.rom")
        val checked = listOf(
            RomStatus(spec(RomCatalog.IIGS_ROM03), RomValidationState.VALID),
            RomStatus(disk2, RomValidationState.MISSING)
        )
        assertEquals(listOf(disk2), RomCatalog.missingAmong(checked).map { it.spec })
    }

    @Test
    fun statusesCanLeaveTheIigsRomsOut() {
        val names = RomCatalog.statuses(temporaryFolder.root, includeIigs = false).map { it.spec.canonicalName }
        assertTrue(RomCatalog.IIGS_ROM03 !in names && RomCatalog.IIGS_ROM01 !in names)
        assertEquals(RomCatalog.specs.size - 2, names.size)
    }
}
