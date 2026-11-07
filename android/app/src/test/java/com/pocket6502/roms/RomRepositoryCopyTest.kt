package com.pocket6502.roms

import com.pocket6502.core.AppleRoms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class RomRepositoryCopyTest {

    @Test
    fun everyRomFitsTheCopyLimit() {
        assertTrue(AppleRoms.catalog.specs.all { it.size <= RomRepository.MAX_ROM_BYTES })
    }

    @Test
    fun copyAtMostCopiesAFileUpToTheLimit() {
        val out = ByteArrayOutputStream()
        assertTrue(RomRepository.copyAtMost(ByteArrayInputStream(ByteArray(16_384)), out, 16_384))
        assertEquals(16_384, out.size())
    }

    @Test
    fun copyAtMostStopsPastTheLimit() {
        val out = ByteArrayOutputStream()
        assertFalse(RomRepository.copyAtMost(ByteArrayInputStream(ByteArray(100_000)), out, 65_536))
        assertTrue(out.size() <= 65_536)
    }
}
