package com.pocket6502.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KegsDriveLightsTest {
    private val off = 0
    private val read = 1
    private val write = 2
    private val oneSided = -1

    @Test
    fun selectedDriveIsActiveWithItsTrack() {
        assertArrayEquals(
            intArrayOf(read, off, 1, 17, 0, 0, oneSided),
            KegsDriveLights.snapshot(
                KegsDriveLight(read, 17, side = null, selected = true),
                KegsDriveLight(off, 3, side = null, selected = false),
                d1Protected = false, d2Protected = false
            )
        )
        assertArrayEquals(
            intArrayOf(off, write, 2, 40, 0, 1, 1),
            KegsDriveLights.snapshot(
                KegsDriveLight(off, 5, side = 0, selected = false),
                KegsDriveLight(write, 40, side = 1, selected = true),
                d1Protected = false, d2Protected = true
            )
        )
    }

    @Test
    fun motorOffKeepsTheSelectedDrivesHead() {
        assertArrayEquals(
            intArrayOf(off, off, 2, 9, 1, 0, 0),
            KegsDriveLights.snapshot(
                KegsDriveLight(off, 30, side = 1, selected = false),
                KegsDriveLight(off, 9, side = 0, selected = true),
                d1Protected = true, d2Protected = false
            )
        )
    }

    @Test
    fun neitherSelectedOrNoDisksShowsDriveOne() {
        assertArrayEquals(
            intArrayOf(off, off, 1, 30, 0, 0, 1),
            KegsDriveLights.snapshot(
                KegsDriveLight(off, 30, side = 1, selected = false),
                KegsDriveLight(off, 9, side = 0, selected = false),
                d1Protected = false, d2Protected = false
            )
        )
        assertArrayEquals(intArrayOf(off, off, 1, 0, 0, 0, oneSided), KegsDriveLights.snapshot(null, null, false, false))
    }

    @Test
    fun readsTheNativeValues() {
        assertEquals(KegsDriveLight(write, 12, side = 1, selected = true), KegsDriveLight.of(intArrayOf(2, 12, 1, 1)))
        assertEquals(KegsDriveLight(read, 3, side = null, selected = false), KegsDriveLight.of(intArrayOf(1, 3, -1, 0)))
        assertNull(KegsDriveLight.of(null))
        assertNull(KegsDriveLight.of(intArrayOf(1, 2, 3)))
    }
}
