package com.pocket6502.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiskActivityUiTest {
    private val off = 0
    private val read = 1
    private val write = 2

    @Test
    fun theEnginesArrayIsReadAsD1AndD2() {
        val activity = DiskActivityUi.fromEngine(intArrayOf(read, write, 2, 17, 0, 1, 1))!!
        assertEquals(SlotActivity(read, writeProtected = false), activity.of(D1))
        assertEquals(SlotActivity(write, writeProtected = true), activity.of(D2))
        assertEquals(D2, activity.active)
        assertEquals(17, activity.track)
        assertEquals(1, activity.side)
    }

    @Test
    fun activeDriveOneIsD1AndAFiveInchDriveHasNoSide() {
        val activity = DiskActivityUi.fromEngine(intArrayOf(read, off, 1, 3, 0, 0, -1))!!
        assertEquals(D1, activity.active)
        assertNull(activity.side)
    }

    @Test
    fun anOlderShortArrayStillReadsAndATooShortOneDoesnt() {
        val activity = DiskActivityUi.fromEngine(intArrayOf(off, read, 2, 5))!!
        assertFalse(activity.anyProtected)
        assertNull(activity.side)
        assertNull(DiskActivityUi.fromEngine(intArrayOf(1, 2, 3)))
    }

    @Test
    fun writeProtectIsSetPerDrive() {
        val activity = DiskActivityUi.IDLE.withProtected(D2, true)
        assertTrue(activity.isProtected(D2))
        assertFalse(activity.isProtected(D1))
        assertTrue(activity.anyProtected)
        assertFalse(activity.withProtected(D2, false).anyProtected)
    }
}
