package com.pocket6502.core

import com.rainbowdev.pocket.core.DriveStatus
import com.rainbowdev.pocket.core.SlotActivity
import com.rainbowdev.pocket.media.D1
import com.rainbowdev.pocket.media.D2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppleWinDriveLightsTest {
    /** Disk_Status_e. */
    private val off = 0
    private val read = 1
    private val write = 2

    @Test
    fun theNativeArrayIsReadAsD1AndD2() {
        val activity = AppleWinDriveLights.of(intArrayOf(read, write, 2, 17, 0, 1))!!
        assertEquals(SlotActivity(DriveStatus.READING, writeProtected = false), activity.of(D1))
        assertEquals(SlotActivity(DriveStatus.WRITING, writeProtected = true), activity.of(D2))
        assertEquals(D2, activity.active)
        assertEquals(17, activity.track)
        assertNull("a 5.25\" drive has no side", activity.side)
    }

    @Test
    fun activeDriveOneIsD1AndAnUnknownStatusIsOff() {
        val activity = AppleWinDriveLights.of(intArrayOf(off, 5, 1, 3, 0, 0))!!
        assertEquals(D1, activity.active)
        assertEquals(DriveStatus.OFF, activity.of(D1).status)
        assertEquals(DriveStatus.OFF, activity.of(D2).status)
    }

    @Test
    fun noneOrAShortArrayIsNoActivity() {
        assertNull(AppleWinDriveLights.of(null))
        assertNull(AppleWinDriveLights.of(intArrayOf(read, off, 1, 3)))
    }
}
