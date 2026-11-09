package com.rainbowdev.pocket.core

import com.rainbowdev.pocket.media.D1
import com.rainbowdev.pocket.media.D2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveActivityTest {
    @Test
    fun writeProtectIsSetPerDrive() {
        val activity = DriveActivity.IDLE.withProtected(D2, true)
        assertTrue(activity.isProtected(D2))
        assertFalse(activity.isProtected(D1))
        assertTrue(activity.anyProtected)
        assertFalse(activity.withProtected(D2, false).anyProtected)
    }

    @Test
    fun theActiveStatusIsTheActiveDrives() {
        val activity = DriveActivity(
            slots = mapOf(D1 to SlotActivity(DriveStatus.READING), D2 to SlotActivity(DriveStatus.WRITING)),
            active = D2
        )
        assertEquals(DriveStatus.WRITING, activity.activeStatus)
        assertEquals(DriveStatus.OFF, DriveActivity.IDLE.activeStatus)
    }
}
