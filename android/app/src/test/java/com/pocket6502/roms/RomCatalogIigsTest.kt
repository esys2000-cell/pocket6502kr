package com.pocket6502.roms

import com.pocket6502.core.AppleModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RomCatalogIigsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val iigs = 4
    private val iigsNames = IigsRom.entries.map { it.fileName }.toSet()
    private fun spec(rom: IigsRom) = spec(rom.fileName)
    private fun spec(name: String) = requireNotNull(RomCatalog.find(name))

    @Test
    fun iigsNeedsOnlyItsOwnRomsNotAppleWinsDiskFirmware() {
        val names = RomCatalog.requiredFor(modelId = iigs, hardDisk = true).map(RomSpec::canonicalName)
        assertEquals(iigsNames, names.toSet())
    }

    @Test
    fun aChosenIigsRomIsTheOnlyOneNeeded() {
        for (rom in IigsRom.entries) {
            val names = RomCatalog.requiredFor(iigs, hardDisk = false, iigsRom = rom).map(RomSpec::canonicalName)
            assertEquals(listOf(rom.fileName), names)
        }
    }

    @Test
    fun appleWinModelsDontNeedTheIigsRoms() {
        for (model in 0..3) {
            val names = RomCatalog.requiredFor(model, hardDisk = true).map(RomSpec::canonicalName)
            assertTrue(names.none { it in iigsNames })
            assertTrue("model $model needs its own ROM", names.any { iigs !in spec(it).models && model in spec(it).models })
        }
    }

    @Test
    fun appleWinModelsIgnoreAnIigsRomChoice() {
        for (model in 0..3) {
            assertEquals(RomCatalog.requiredFor(model, true), RomCatalog.requiredFor(model, true, IigsRom.ROM_01))
        }
    }

    @Test
    fun withNoIigsRomBothAreReportedMissing() {
        val missing = RomCatalog.missingFor(temporaryFolder.root, iigs, hardDisk = false)
        assertEquals(iigsNames, missing.map { it.spec.canonicalName }.toSet())
    }

    @Test
    fun eitherIigsRomIsEnough() {
        for ((valid, other) in listOf(IigsRom.ROM_01 to IigsRom.ROM_03, IigsRom.ROM_03 to IigsRom.ROM_01)) {
            val checked = listOf(
                RomStatus(spec(valid), RomValidationState.VALID),
                RomStatus(spec(other), RomValidationState.MISSING)
            )
            assertEquals(emptyList<RomStatus>(), RomCatalog.missingAmong(checked))
        }
    }

    /** ROM SETUP shows the IIgs READY with either ROM, as the boot starts it. */
    @Test
    fun theIigsIsReadyWithEitherRomButNotWithNeither() {
        for (rom in IigsRom.entries) {
            assertTrue(RomCatalog.readyFor(iigs, listOf(RomStatus(spec(rom), RomValidationState.VALID)), bundledBuild = false))
        }
        val neither = IigsRom.entries.map { RomStatus(spec(it), RomValidationState.MISSING) }
        assertFalse(RomCatalog.readyFor(iigs, neither, bundledBuild = false))
        assertFalse(RomCatalog.readyFor(iigs, emptyList(), bundledBuild = false))
    }

    /** A bundled build has AppleWin's ROMs built in, never the IIgs's: KEGS reads those from the ROM folder. */
    @Test
    fun aBundledBuildStillNeedsTheIigsRomsFromTheFolder() {
        assertTrue(RomCatalog.readyFor(3, emptyList(), bundledBuild = true))
        assertFalse(RomCatalog.readyFor(iigs, emptyList(), bundledBuild = true))
        assertTrue(RomCatalog.readyFor(iigs, listOf(RomStatus(spec(IigsRom.ROM_01), RomValidationState.VALID)), bundledBuild = true))
        assertTrue(RomCatalog.allBuiltIn(3, hardDisk = true, bundledBuild = true))
        assertFalse(RomCatalog.allBuiltIn(iigs, hardDisk = false, bundledBuild = true))
        assertFalse(RomCatalog.allBuiltIn(3, hardDisk = false, bundledBuild = false))
    }

    @Test
    fun aWrongIigsRomDoesntCountAsThere() {
        val checked = listOf(
            RomStatus(spec(IigsRom.ROM_03), RomValidationState.INVALID_HASH),
            RomStatus(spec(IigsRom.ROM_01), RomValidationState.MISSING)
        )
        assertEquals(2, RomCatalog.missingAmong(checked).size)
    }

    @Test
    fun ungroupedRomsAreStillEachRequired() {
        val disk2 = spec("DISK2.rom")
        val checked = listOf(
            RomStatus(spec(IigsRom.ROM_03), RomValidationState.VALID),
            RomStatus(disk2, RomValidationState.MISSING)
        )
        assertEquals(listOf(disk2), RomCatalog.missingAmong(checked).map { it.spec })
    }

    @Test
    fun statusesListEveryRomTheIigsOnesToo() {
        val names = RomCatalog.statuses(temporaryFolder.root).map { it.spec.canonicalName }
        assertTrue(iigsNames.all { it in names })
        assertEquals(RomCatalog.specs.size, names.size)
    }

    /** RomCatalog can't see AppleModel (core depends on roms): its copy of the IIgs's id must agree. */
    @Test
    fun theCatalogsIigsIdIsAppleModelsIigs() {
        assertTrue(IigsRom.entries.all { AppleModel.IIGS.nativeId in spec(it).models })
        assertEquals(iigsNames, RomCatalog.requiredFor(AppleModel.IIGS.nativeId, hardDisk = false).map { it.canonicalName }.toSet())
    }

    @Test
    fun autoPrefersRom03ThenRom01() {
        assertEquals(IigsRom.ROM_03, IigsRom.auto(setOf(IigsRom.ROM_01, IigsRom.ROM_03)))
        assertEquals(IigsRom.ROM_01, IigsRom.auto(setOf(IigsRom.ROM_01)))
        assertNull(IigsRom.auto(emptySet()))
    }

    @Test
    fun onlyValidIigsRomsAreAvailable() {
        val statuses = listOf(
            RomStatus(spec(IigsRom.ROM_03), RomValidationState.INVALID_HASH),
            RomStatus(spec(IigsRom.ROM_01), RomValidationState.VALID),
            RomStatus(spec("DISK2.rom"), RomValidationState.VALID)
        )
        assertEquals(setOf(IigsRom.ROM_01), IigsRom.availableIn(statuses))
    }

    @Test
    fun aSavedChoiceReadsBackAndAnUnknownOneIsAuto() {
        for (rom in IigsRom.entries) assertEquals(rom, IigsRom.fromLabel(rom.label))
        assertNull(IigsRom.fromLabel("02"))
        assertNull(IigsRom.fromLabel(null))
    }
}
