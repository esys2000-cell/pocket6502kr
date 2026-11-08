package com.pocket6502.core

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Why the IIgs keeps a disk write-protected, as the user is told. */
class KegsWriteProtectTest {
    @Test
    fun aZippedDiskSaysItIsZipped() {
        assertTrue(KegsWriteProtect.staysOnReason(KegsBridge.PACKED_DISK)!!.startsWith("This disk is zipped."))
    }

    @Test
    fun aNibSaysWhyNotThatItIsZipped() {
        assertTrue(KegsWriteProtect.staysOnReason(KegsBridge.NIB_READ_ONLY)!!.startsWith("The IIgs emulator can only read .nib disks"))
    }

    @Test
    fun aFileKegsCantWriteSaysSo() {
        assertTrue(KegsWriteProtect.staysOnReason(KegsBridge.READ_ONLY_FILE)!!.startsWith("The IIgs emulator can't write to this disk's file"))
    }

    @Test
    fun anyOtherResultLetsTheUserChoose() {
        assertNull(KegsWriteProtect.staysOnReason(0))
        assertNull(KegsWriteProtect.staysOnReason(KegsBridge.EMPTY_DRIVE))
    }
}
