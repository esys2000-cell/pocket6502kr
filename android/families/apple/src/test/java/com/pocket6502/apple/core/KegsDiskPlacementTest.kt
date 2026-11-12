package com.pocket6502.apple.core

import com.pocket6502.apple.core.KegsDiskPlacement.SLOT_35
import com.pocket6502.apple.core.KegsDiskPlacement.SLOT_525
import com.pocket6502.apple.core.KegsDiskPlacement.SLOT_HARD_DISK
import org.junit.Assert.assertEquals
import org.junit.Test

class KegsDiskPlacementTest {
    @Test
    fun slotComesFromTheImageSize() {
        assertEquals(SLOT_525, KegsDiskPlacement.slotFor(143_360))      // .dsk / .do / .po
        assertEquals(SLOT_525, KegsDiskPlacement.slotFor(232_960))      // .nib
        assertEquals(SLOT_35, KegsDiskPlacement.slotFor(819_200))       // 800 KB .po
        assertEquals(SLOT_35, KegsDiskPlacement.slotFor(819_264))       // 800 KB .2mg
        assertEquals(SLOT_HARD_DISK, KegsDiskPlacement.slotFor(32L * 1024 * 1024))
    }

    @Test
    fun twoDisksOfOneKindGoInDrivesOneAndTwo() {
        assertEquals(
            listOf(KegsPlace(SLOT_35, 0), KegsPlace(SLOT_35, 1), null),
            KegsDiskPlacement.place(listOf(SLOT_35, SLOT_35, null))
        )
    }

    @Test
    fun differentKindsEachTakeDriveOneOfTheirSlot() {
        assertEquals(
            listOf(KegsPlace(SLOT_35, 0), KegsPlace(SLOT_525, 0), KegsPlace(SLOT_HARD_DISK, 0)),
            KegsDiskPlacement.place(listOf(SLOT_35, SLOT_525, SLOT_HARD_DISK))
        )
    }

    @Test
    fun aHardDiskImageInD1PushesTheHardDiskToDriveTwo() {
        assertEquals(
            listOf(KegsPlace(SLOT_HARD_DISK, 0), null, KegsPlace(SLOT_HARD_DISK, 1)),
            KegsDiskPlacement.place(listOf(SLOT_HARD_DISK, null, SLOT_HARD_DISK))
        )
    }

    @Test
    fun anEmptyD1LeavesDriveOneFreeForD2() {
        assertEquals(
            listOf(null, KegsPlace(SLOT_525, 0), null),
            KegsDiskPlacement.place(listOf(null, SLOT_525, null))
        )
    }
}
