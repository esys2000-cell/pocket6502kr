package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Which slot BOOT puts a disk in ([bootSlotFor]), and a file tapped in the library's list ([slotFor]). */
class BootSlotsTest {
    private val slots = OrbSlots.ALL

    @Test
    fun aTappedFileGoesToTheHighlightedDriveWhenItTakesIt() {
        assertEquals("D2 picked, a disk D2 takes", OrbSlots.D2, slots.slotFor("Karateka.dsk", OrbSlots.D2))
        assertEquals("a zip: any drive may take one", OrbSlots.D2, slots.slotFor("Karateka.zip", OrbSlots.D2))
    }

    @Test
    fun aTappedFileTheHighlightedDriveCantTakeGoesToTheSlotThatDoes() {
        assertEquals(OrbSlots.TAPE, slots.slotFor("Pitfall.tap", OrbSlots.D1))
        assertEquals(OrbSlots.CARTRIDGE, slots.slotFor("Gorf.crt", OrbSlots.D2))
        assertNull("nothing takes it", slots.slotFor("Notes.txt", OrbSlots.D1))
    }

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
