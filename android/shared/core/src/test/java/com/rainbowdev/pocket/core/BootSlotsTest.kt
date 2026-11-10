package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Which slot BOOT puts a disk in: the booting one that takes it ([bootSlotFor]). */
class BootSlotsTest {
    private val slots = OrbSlots.ALL

    @Test
    fun eachDiskGoesToTheBootingSlotOfItsKind() {
        assertEquals(OrbSlots.D1, slots.bootSlotFor("Karateka.DSK"))
        assertEquals(OrbSlots.HD, slots.bootSlotFor("Total Replay.hdv"))
        assertEquals(OrbSlots.TAPE, slots.bootSlotFor("Pitfall.tap"))
        assertEquals(OrbSlots.CARTRIDGE, slots.bootSlotFor("Gorf.crt"))
        assertNull(slots.bootSlotFor("Notes.txt"))
    }

    @Test
    fun slotsThatDontBootAreNeverTheAnswer() {
        assertNull(listOf(OrbSlots.D2).bootSlotFor("Karateka.dsk"))
    }

    @Test
    fun theOrbsBootingSlotsTakeDifferentFormats() {
        requireOneBootSlotPerFormat(slots)
    }

    @Test
    fun twoBootingSlotsTakingOneFormatAreRefused() {
        val tapeAlsoDsk = OrbSlots.TAPE.copy(formats = setOf("tap", "dsk"))
        assertThrows(IllegalArgumentException::class.java) { requireOneBootSlotPerFormat(listOf(OrbSlots.D1, tapeAlsoDsk)) }
    }
}
