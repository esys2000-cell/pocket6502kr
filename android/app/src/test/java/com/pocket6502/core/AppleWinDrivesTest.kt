package com.pocket6502.core

import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.D1
import com.rainbowdev.pocket.media.D2
import com.rainbowdev.pocket.media.HD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Which AppleWin drive each of the app's slots is. */
class AppleWinDrivesTest {
    @Test
    fun theFloppiesAreDiskIiDrivesOneAndTwoAndTheHardDiskIsHardDiskOne() {
        assertEquals(AppleWinDrives.Floppy(1), AppleWinDrives.of(D1))
        assertEquals(AppleWinDrives.Floppy(2), AppleWinDrives.of(D2))
        assertEquals(AppleWinDrives.HardDisk(1), AppleWinDrives.of(HD))
    }

    @Test
    fun aDiskIiDriveIsItsSlot() {
        assertEquals(D1, AppleWinDrives.floppySlot(1))
        assertEquals(D2, AppleWinDrives.floppySlot(2))
        assertEquals(D1, AppleWinDrives.floppySlot(0))
    }

    @Test
    fun aSlotAppleWinHasntGotIsAMistake() {
        assertThrows(IllegalArgumentException::class.java) { AppleWinDrives.of(SlotId(9)) }
    }
}
