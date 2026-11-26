package com.rainbowdev.pocket.design.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DrivePillTextTest {
    @Test
    fun fiveAndAQuarterInchShowsTrackOnly() {
        assertEquals("T17", drivePillText(17, side = null, mode = ""))
        assertEquals("T03 R", drivePillText(3, side = null, mode = "R"))
    }

    @Test
    fun aDriveWhoseHeadIsntReportedShowsNoTrack() {
        assertEquals("no made-up T00", "", drivePillText(null, side = null, mode = ""))
        assertEquals("R", drivePillText(null, side = 1, mode = "R"))
    }

    @Test
    fun threeAndAHalfInchShowsTheSide() {
        assertEquals("T43·1 R", drivePillText(43, side = 1, mode = "R"))
        assertEquals("T00·0", drivePillText(0, side = 0, mode = ""))
        assertEquals("T79·1 W", drivePillText(79, side = 1, mode = "W"))
    }
}
