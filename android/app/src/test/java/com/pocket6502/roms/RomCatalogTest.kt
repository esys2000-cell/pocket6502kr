package com.pocket6502.roms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RomCatalogTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun enhancedModelRequiresSystemVideoAndBothDiskFirmwareFiles() {
        val names = RomCatalog.requiredFor(modelId = 3, hardDisk = false)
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
        val needed = RomCatalog.requiredFor(modelId = 3, hardDisk = false)
        val allValid = needed.map { RomStatus(it, RomValidationState.VALID) }
        assertTrue(RomCatalog.readyFor(3, allValid, bundledBuild = false))
        assertFalse(RomCatalog.readyFor(3, allValid.drop(1), bundledBuild = false))
        assertFalse(RomCatalog.readyFor(3, allValid.mapIndexed { i, s ->
            if (i == 0) s.copy(state = RomValidationState.INVALID_HASH) else s
        }, bundledBuild = false))
        assertFalse("the Enhanced IIe's ROMs aren't the II's", RomCatalog.readyFor(0, allValid, bundledBuild = false))
    }

    @Test
    fun hardDiskAddsSmartPortFirmware() {
        val names = RomCatalog.requiredFor(modelId = 0, hardDisk = true)
            .map(RomSpec::canonicalName)

        assertTrue("HDC-SmartPort.bin" in names)
    }

    @Test
    fun filenameMatchingIsCaseInsensitive() {
        assertEquals(
            "DISK2-13sector.rom",
            RomCatalog.find("disk2-13SECTOR.ROM")?.canonicalName
        )
    }

    @Test
    fun validationDistinguishesSizeAndHashFailures() {
        val file = temporaryFolder.newFile("fixture.rom")
        file.writeText("abc")
        val matchingSpec = RomSpec(
            canonicalName = file.name,
            size = 3,
            sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        )

        assertEquals(RomValidationState.VALID, RomCatalog.validate(file, matchingSpec))
        assertEquals(
            RomValidationState.INVALID_SIZE,
            RomCatalog.validate(file, matchingSpec.copy(size = 4))
        )
        assertEquals(
            RomValidationState.INVALID_HASH,
            RomCatalog.validate(file, matchingSpec.copy(sha256 = "00"))
        )
    }
}
