package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.WriteProtectResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The IIgs bridge's WRITE PROTECT codes, and why it keeps a disk protected, as the user is told. */
class KegsWriteProtectTest {
    private fun reason(code: Int): String = (KegsWriteProtect.result(code) as WriteProtectResult.StaysOn).reason

    @Test
    fun aZippedDiskSaysItIsZipped() {
        assertTrue(reason(KegsBridge.PACKED_DISK).startsWith("This disk is zipped."))
    }

    @Test
    fun aNibSaysWhyNotThatItIsZipped() {
        assertTrue(reason(KegsBridge.NIB_READ_ONLY).startsWith("The IIgs emulator can only read .nib disks"))
    }

    @Test
    fun aFileKegsCantWriteSaysSo() {
        assertTrue(reason(KegsBridge.READ_ONLY_FILE).startsWith("The IIgs emulator can't write to this disk's file"))
    }

    @Test
    fun zeroIsSetAndAnyOtherCodeFailed() {
        assertEquals(WriteProtectResult.Set, KegsWriteProtect.result(0))
        assertEquals(WriteProtectResult.Failed(KegsBridge.EMPTY_DRIVE), KegsWriteProtect.result(KegsBridge.EMPTY_DRIVE))
    }
}
