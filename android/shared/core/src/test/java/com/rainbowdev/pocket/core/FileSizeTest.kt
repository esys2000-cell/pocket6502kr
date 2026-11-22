package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FileSizeTest {
    @Test
    fun aSizeIsSaidInTheLargestUnitItReaches() {
        assertEquals("0 bytes", FileSize.text(0))
        assertEquals("1 byte", FileSize.text(1))
        assertEquals("1,023 bytes", FileSize.text(1023))
        assertEquals("1 KB", FileSize.text(1024))
        assertEquals("140 KB", FileSize.text(143_360))
        assertEquals("1.5 MB", FileSize.text(1_572_864))
        assertEquals("2.1 GB", FileSize.text(2_254_857_830))
    }

    @Test
    fun aLimitJustOverAUnitIsntRoundedToZero() {
        assertEquals("a limit a little over 64 KB, not \"0 MB\"", "64 KB", FileSize.text(0x10000L + 2 + 26))
        assertEquals("16 MB", FileSize.text(16L * 1024 * 1024))
    }

    @Test
    fun theLargestSizeAFileCanHaveStillReadsAsANumberAndAUnit() {
        assertEquals("8 EB", FileSize.text(Long.MAX_VALUE))
    }

    @Test
    fun anExactSizeIsGroupedInThousands() {
        assertEquals("16,384 bytes", FileSize.inBytes(16_384))
        assertEquals("1 byte", FileSize.inBytes(1))
    }
}
