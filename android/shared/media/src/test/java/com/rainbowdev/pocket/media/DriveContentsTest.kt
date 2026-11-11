package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.D2
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.SlotId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The drives as the library and browser show them. */
class DriveContentsTest {
    private val drives = DriveContents.of(OrbSlots.ALL) { id ->
        when (id) {
            OrbSlots.D2.id -> "Side B.dsk"
            OrbSlots.HD.id -> "Total Replay.hdv"
            else -> null
        }
    }

    @Test
    fun eachSlotInOrderWithItsDisk() {
        assertEquals(listOf("D1", "D2", "HD", "T", "C"), drives.map { it.slot.label })
        assertEquals(listOf(null, "Side B.dsk", "Total Replay.hdv", null, null), drives.map { it.diskName })
    }

    @Test
    fun aDiskIsFoundInWhicheverDriveHoldsIt() {
        assertTrue(drives.holds("Side B.dsk"))
        assertFalse(drives.holds("Side A.dsk"))
        assertEquals(OrbSlots.HD, drives.holding(setOf("Total Replay.hdv", "x.dsk"))?.slot)
        assertNull(drives.holding(setOf("Side A.dsk")))
    }

    @Test
    fun aDiskGoesInTheDrivesThatTakeItsFormat() {
        assertEquals(listOf("D1", "D2"), drives.taking("Side A.dsk").map { it.slot.label })
        assertEquals(listOf("D1", "D2"), drives.taking("Game.dsk.gz").map { it.slot.label })
        assertEquals(emptyList<DriveContents>(), drives.taking("Game.zip"))
        assertEquals(listOf("HD"), drives.taking("Total Replay.HDV").map { it.slot.label })
        assertEquals(emptyList<DriveContents>(), drives.taking("notes.txt"))
    }

    @Test
    fun theTargetIsThePickedDriveWhenTheMachineHasIt() {
        assertEquals(OrbSlots.D2.id, drives.target(OrbSlots.D2.id))
        assertEquals(OrbSlots.D1.id, drives.target(null))
        assertEquals(OrbSlots.D1.id, drives.target(SlotId(9)))
    }
}
