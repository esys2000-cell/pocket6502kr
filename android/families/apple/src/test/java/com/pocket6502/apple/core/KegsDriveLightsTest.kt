package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.DriveActivity
import com.rainbowdev.pocket.core.DriveStatus.OFF
import com.rainbowdev.pocket.core.DriveStatus.READING
import com.rainbowdev.pocket.core.DriveStatus.WRITING
import com.rainbowdev.pocket.core.SlotActivity
import com.rainbowdev.pocket.core.SlotId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KegsDriveLightsTest {
    private fun activity(d1: SlotActivity, d2: SlotActivity, active: SlotId, track: Int?, side: Int?) =
        DriveActivity(mapOf(D1 to d1, D2 to d2), active, track, side)

    @Test
    fun selectedDriveIsActiveWithItsTrack() {
        assertEquals(
            activity(SlotActivity(READING), SlotActivity(OFF), D1, 17, side = null),
            KegsDriveLights.snapshot(
                KegsDriveLight(READING, 17, side = null, selected = true),
                KegsDriveLight(OFF, 3, side = null, selected = false),
                d1Protected = false, d2Protected = false
            )
        )
        assertEquals(
            activity(SlotActivity(OFF), SlotActivity(WRITING, writeProtected = true), D2, 40, side = 1),
            KegsDriveLights.snapshot(
                KegsDriveLight(OFF, 5, side = 0, selected = false),
                KegsDriveLight(WRITING, 40, side = 1, selected = true),
                d1Protected = false, d2Protected = true
            )
        )
    }

    @Test
    fun motorOffKeepsTheSelectedDrivesHead() {
        assertEquals(
            activity(SlotActivity(OFF, writeProtected = true), SlotActivity(OFF), D2, 9, side = 0),
            KegsDriveLights.snapshot(
                KegsDriveLight(OFF, 30, side = 1, selected = false),
                KegsDriveLight(OFF, 9, side = 0, selected = true),
                d1Protected = true, d2Protected = false
            )
        )
    }

    @Test
    fun neitherSelectedOrNoDisksShowsDriveOne() {
        assertEquals(
            activity(SlotActivity(OFF), SlotActivity(OFF), D1, 30, side = 1),
            KegsDriveLights.snapshot(
                KegsDriveLight(OFF, 30, side = 1, selected = false),
                KegsDriveLight(OFF, 9, side = 0, selected = false),
                d1Protected = false, d2Protected = false
            )
        )
        assertEquals(
            "no disk in either: no head to show, not a made-up T00",
            activity(SlotActivity(OFF), SlotActivity(OFF), D1, null, side = null),
            KegsDriveLights.snapshot(null, null, false, false)
        )
    }

    @Test
    fun readsTheNativeValues() {
        assertEquals(KegsDriveLight(WRITING, 12, side = 1, selected = true), KegsDriveLight.of(intArrayOf(2, 12, 1, 1)))
        assertEquals(KegsDriveLight(READING, 3, side = null, selected = false), KegsDriveLight.of(intArrayOf(1, 3, -1, 0)))
        assertEquals(OFF, KegsDriveLight.of(intArrayOf(0, 3, -1, 0))?.light)
        assertNull(KegsDriveLight.of(null))
        assertNull(KegsDriveLight.of(intArrayOf(1, 2, 3)))
    }
}
