package com.pocket6502.apple.core

import com.rainbowdev.pocket.roms.RomSpec
import com.rainbowdev.pocket.roms.RomStatus
import com.rainbowdev.pocket.roms.RomValidationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleRomsTest {
    private val catalog = AppleRoms.catalog

    @Test
    fun enhancedModelRequiresSystemVideoAndBothDiskFirmwareFiles() {
        val names = catalog.requiredFor(model = AppleModel.IIE_ENHANCED, withMedia = emptySet())
            .mapTo(mutableSetOf(), RomSpec::canonicalName)

        assertEquals(4, names.size)
        assertTrue("Apple2e_Enhanced.rom" in names)
        assertTrue("Apple2e_Enhanced_Video.rom" in names)
        assertTrue("DISK2.rom" in names)
        assertTrue("DISK2-13sector.rom" in names)
        assertFalse("HDC-SmartPort.bin" in names)
    }

    /** ROM SETUP's MODEL AVAILABILITY: a model is READY once every ROM it starts from is valid. */
    @Test
    fun aModelIsReadyOnlyWithEveryRomItNeeds() {
        val needed = catalog.requiredFor(model = AppleModel.IIE_ENHANCED, withMedia = emptySet())
        val allValid = needed.map { RomStatus(it, RomValidationState.VALID) }
        assertTrue(catalog.readyFor(AppleModel.IIE_ENHANCED, allValid, bundledBuild = false))
        assertFalse(catalog.readyFor(AppleModel.IIE_ENHANCED, allValid.drop(1), bundledBuild = false))
        assertFalse(catalog.readyFor(AppleModel.IIE_ENHANCED, allValid.mapIndexed { i, s ->
            if (i == 0) s.copy(state = RomValidationState.INVALID_HASH) else s
        }, bundledBuild = false))
        assertFalse("the Enhanced IIe's ROMs aren't the II's", catalog.readyFor(AppleModel.II, allValid, bundledBuild = false))
    }

    @Test
    fun hardDiskAddsSmartPortFirmware() {
        val names = catalog.requiredFor(model = AppleModel.II, withMedia = setOf(AppleSlots.HD.id))
            .map(RomSpec::canonicalName)

        assertTrue("HDC-SmartPort.bin" in names)
    }

    @Test
    fun filenameMatchingIsCaseInsensitive() {
        assertEquals(
            "DISK2-13sector.rom",
            catalog.find("disk2-13SECTOR.ROM")?.canonicalName
        )
    }
}
