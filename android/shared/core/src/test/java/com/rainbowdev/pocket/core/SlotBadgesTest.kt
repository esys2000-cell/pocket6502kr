package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** The badge a slot gives a game card for its disk ([MediaSlot.badgeFor]). */
class SlotBadgesTest {
    private val tape = OrbSlots.TAPE.copy(formats = setOf("tap", "t64"), formatBadges = mapOf("t64" to "T64"))

    @Test
    fun aFileShowsItsKindsBadge() {
        assertEquals("TAPE", OrbSlots.TAPE.badgeFor("Pitfall.tap"))
        assertNull("a floppy has none", OrbSlots.D1.badgeFor("Karateka.dsk"))
    }

    @Test
    fun aFormatWithItsOwnBadgeShowsThatOne() {
        assertEquals("T64", tape.badgeFor("Arkanoid.T64"))
        assertEquals("TAPE", tape.badgeFor("Pitfall.tap"))
    }

    @Test
    fun aBadgeForAFormatTheSlotDoesntTakeIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { OrbSlots.TAPE.copy(formatBadges = mapOf("t64" to "T64")) }
    }
}
