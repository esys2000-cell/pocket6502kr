package com.rainbowdev.pocket.media

import com.pocket6502.core.AppleSlots
import com.rainbowdev.pocket.core.SlotId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The drives as the library and browser show them. */
class DriveContentsTest {
    private val drives = DriveContents.of(AppleSlots.ALL) { id ->
        when (id) {
            AppleSlots.D2.id -> "Side B.dsk"
            AppleSlots.HD.id -> "Total Replay.hdv"
            else -> null
        }
    }

    @Test
    fun eachSlotInOrderWithItsDisk() {
        assertEquals(listOf("D1", "D2", "HD"), drives.map { it.slot.label })
        assertEquals(listOf(null, "Side B.dsk", "Total Replay.hdv"), drives.map { it.diskName })
    }

    @Test
    fun aDiskIsFoundInWhicheverDriveHoldsIt() {
        assertTrue(drives.holds("Side B.dsk"))
        assertFalse(drives.holds("Side A.dsk"))
        assertEquals(AppleSlots.HD, drives.holding(setOf("Total Replay.hdv", "x.dsk"))?.slot)
        assertNull(drives.holding(setOf("Side A.dsk")))
    }

    @Test
    fun aDiskGoesInTheDrivesThatTakeItsFormat() {
        assertEquals(listOf("D1", "D2"), drives.taking("Side A.dsk").map { it.slot.label })
        assertEquals(listOf("D1", "D2"), drives.taking("Game.zip").map { it.slot.label })
        assertEquals(listOf("HD"), drives.taking("Total Replay.HDV").map { it.slot.label })
        assertEquals(emptyList<DriveContents>(), drives.taking("notes.txt"))
    }

    @Test
    fun theTargetIsThePickedDriveWhenTheMachineHasIt() {
        assertEquals(AppleSlots.D2.id, drives.target(AppleSlots.D2.id))
        assertEquals(AppleSlots.D1.id, drives.target(null))
        assertEquals(AppleSlots.D1.id, drives.target(SlotId(9)))
    }
}
