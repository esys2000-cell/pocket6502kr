package com.pocket6502.core

import com.pocket6502.roms.RomChoice
import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomSpec
import com.pocket6502.roms.RomStatus
import com.pocket6502.roms.RomValidationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppleRomsIigsTest {
    private val catalog = AppleRoms.catalog

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val iigs = 4
    private val iigsNames = IigsRom.entries.map { it.fileName }.toSet()
    private fun spec(rom: IigsRom) = spec(rom.fileName)
    private fun spec(name: String) = requireNotNull(catalog.find(name))

    @Test
    fun iigsNeedsOnlyItsOwnRomsNotAppleWinsDiskFirmware() {
        val names = catalog.requiredFor(modelId = iigs, withMedia = setOf(AppleSlots.HD.id.number)).map(RomSpec::canonicalName)
        assertEquals(iigsNames, names.toSet())
    }

    @Test
    fun aChosenIigsRomIsTheOnlyOneNeeded() {
        for (rom in IigsRom.entries) {
            val names = catalog.requiredFor(iigs, withMedia = emptySet(), choice = rom).map(RomSpec::canonicalName)
            assertEquals(listOf(rom.fileName), names)
        }
    }

    @Test
    fun appleWinModelsDontNeedTheIigsRoms() {
        for (model in 0..3) {
            val names = catalog.requiredFor(model, withMedia = setOf(AppleSlots.HD.id.number)).map(RomSpec::canonicalName)
            assertTrue(names.none { it in iigsNames })
            assertTrue("model $model needs its own ROM", names.any { iigs !in spec(it).models && model in spec(it).models })
        }
    }

    @Test
    fun appleWinModelsIgnoreAnIigsRomChoice() {
        for (model in 0..3) {
            assertEquals(catalog.requiredFor(model, setOf(AppleSlots.HD.id.number)), catalog.requiredFor(model, setOf(AppleSlots.HD.id.number), IigsRom.ROM_01))
        }
    }

    @Test
    fun withNoIigsRomBothAreReportedMissing() {
        val missing = catalog.missingFor(temporaryFolder.root, iigs, withMedia = emptySet())
        assertEquals(iigsNames, missing.map { it.spec.canonicalName }.toSet())
    }

    @Test
    fun eitherIigsRomIsEnough() {
        for ((valid, other) in listOf(IigsRom.ROM_01 to IigsRom.ROM_03, IigsRom.ROM_03 to IigsRom.ROM_01)) {
            val checked = listOf(
                RomStatus(spec(valid), RomValidationState.VALID),
                RomStatus(spec(other), RomValidationState.MISSING)
            )
            assertEquals(emptyList<RomStatus>(), catalog.missingAmong(checked))
        }
    }

    /** ROM SETUP shows the IIgs READY with either ROM, as the boot starts it. */
    @Test
    fun theIigsIsReadyWithEitherRomButNotWithNeither() {
        for (rom in IigsRom.entries) {
            assertTrue(catalog.readyFor(iigs, listOf(RomStatus(spec(rom), RomValidationState.VALID)), bundledBuild = false))
        }
        val neither = IigsRom.entries.map { RomStatus(spec(it), RomValidationState.MISSING) }
        assertFalse(catalog.readyFor(iigs, neither, bundledBuild = false))
        assertFalse(catalog.readyFor(iigs, emptyList(), bundledBuild = false))
    }

    /** A bundled build has AppleWin's ROMs built in, never the IIgs's: KEGS reads those from the ROM folder. */
    @Test
    fun aBundledBuildStillNeedsTheIigsRomsFromTheFolder() {
        assertTrue(catalog.readyFor(3, emptyList(), bundledBuild = true))
        assertFalse(catalog.readyFor(iigs, emptyList(), bundledBuild = true))
        assertTrue(catalog.readyFor(iigs, listOf(RomStatus(spec(IigsRom.ROM_01), RomValidationState.VALID)), bundledBuild = true))
        assertTrue(catalog.allBuiltIn(3, withMedia = setOf(AppleSlots.HD.id.number), bundledBuild = true))
        assertFalse(catalog.allBuiltIn(iigs, withMedia = emptySet(), bundledBuild = true))
        assertFalse(catalog.allBuiltIn(3, withMedia = emptySet(), bundledBuild = false))
    }

    @Test
    fun aWrongIigsRomDoesntCountAsThere() {
        val checked = listOf(
            RomStatus(spec(IigsRom.ROM_03), RomValidationState.INVALID_HASH),
            RomStatus(spec(IigsRom.ROM_01), RomValidationState.MISSING)
        )
        assertEquals(2, catalog.missingAmong(checked).size)
    }

    @Test
    fun ungroupedRomsAreStillEachRequired() {
        val disk2 = spec("DISK2.rom")
        val checked = listOf(
            RomStatus(spec(IigsRom.ROM_03), RomValidationState.VALID),
            RomStatus(disk2, RomValidationState.MISSING)
        )
        assertEquals(listOf(disk2), catalog.missingAmong(checked).map { it.spec })
    }

    @Test
    fun statusesListEveryRomTheIigsOnesToo() {
        val names = catalog.statuses(temporaryFolder.root).map { it.spec.canonicalName }
        assertTrue(iigsNames.all { it in names })
        assertEquals(catalog.specs.size, names.size)
    }

    @Test
    fun onlyTheIigsHasRomChoicesNewestFirst() {
        assertEquals(IigsRom.entries.toList(), catalog.choicesFor(iigs))
        for (model in 0..3) assertEquals(emptyList<Any>(), catalog.choicesFor(model))
    }

    @Test
    fun autoChoiceIsTheNewestValidIigsRom() {
        fun status(rom: IigsRom, state: RomValidationState) = RomStatus(spec(rom), state)
        assertEquals(IigsRom.ROM_03, catalog.autoChoice(iigs, IigsRom.entries.map { status(it, RomValidationState.VALID) }))
        assertEquals(IigsRom.ROM_01, catalog.autoChoice(iigs, listOf(
            status(IigsRom.ROM_03, RomValidationState.INVALID_HASH), status(IigsRom.ROM_01, RomValidationState.VALID))))
        assertNull(catalog.autoChoice(iigs, emptyList()))
        assertNull("the II has no choices", catalog.autoChoice(0, IigsRom.entries.map { status(it, RomValidationState.VALID) }))
    }

    @Test
    fun autoPrefersRom03ThenRom01() {
        assertEquals(IigsRom.ROM_03, IigsRom.auto(setOf(IigsRom.ROM_01, IigsRom.ROM_03)))
        assertEquals(IigsRom.ROM_01, IigsRom.auto(setOf(IigsRom.ROM_01)))
        assertNull(IigsRom.auto(emptySet()))
    }

    @Test
    fun onlyValidRomChoicesAreAvailable() {
        val statuses = listOf(
            RomStatus(spec(IigsRom.ROM_03), RomValidationState.INVALID_HASH),
            RomStatus(spec(IigsRom.ROM_01), RomValidationState.VALID),
            RomStatus(spec("DISK2.rom"), RomValidationState.VALID)
        )
        assertEquals(setOf<RomChoice>(IigsRom.ROM_01), RomCatalog.validChoices(statuses))
    }

    @Test
    fun aSavedChoiceReadsBackAndAnUnknownOneIsAuto() {
        for (rom in IigsRom.entries) assertEquals(rom, IigsRom.fromLabel(rom.label))
        assertNull(IigsRom.fromLabel("02"))
        assertNull(IigsRom.fromLabel(null))
    }
}
