package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PackingTest {

    @Test
    fun onlyZipAndGzArePacked() {
        assertTrue(Packing.isPacked("/x/a.ZIP"))
        assertTrue(Packing.isPacked("/x/a.po.gz"))
        assertFalse(Packing.isPacked("/x/a.2mg"))
        assertFalse(Packing.isPacked("/x/a.woz"))
    }

    @Test
    fun onlyAZipIsAZip() {
        assertTrue(Packing.isZip("game.ZIP"))
        assertFalse(Packing.isZip("game.dsk"))
        assertFalse(Packing.isZip("game.gz"))
    }

    /** A .gz holds the file it's named after, one level only. */
    @Test
    fun aGzsDiskIsInItsName() {
        assertEquals("Game.d64", Packing.diskName("Game.d64.GZ"))
        assertEquals("Game.d64", Packing.diskName("Game.d64"))
        assertEquals("game", Packing.diskName("game.gz"))
        assertNull(Packing.diskName("Game.dsk.zip.gz"))
        assertNull(Packing.diskName("Game.d64.gz.gz"))
    }

    /** A drive takes a .gz of a disk it takes, and nothing else packed by name. */
    @Test
    fun aDriveTakesAGzOfItsDisk() {
        assertTrue(OrbSlots.HD.takes("Total Replay.hdv.gz"))
        assertFalse(OrbSlots.D1.takes("Total Replay.hdv.gz"))
        assertFalse(OrbSlots.D1.takes("game.gz"))
        assertFalse(OrbSlots.D1.takes("Game.zip.gz"))
    }

    /** A zip's disk is known only by reading it: by name, a drive may take any zip. */
    @Test
    fun aDriveMayTakeAnyZip() {
        assertFalse(OrbSlots.D1.takes("Game.zip"))
        assertTrue(OrbSlots.D1.mayTake("Game.ZIP"))
        assertTrue(OrbSlots.D1.mayTake("Game.dsk"))
        assertFalse(OrbSlots.D1.mayTake("Game.hdv"))
    }

    @Test
    fun aZipsDiskIsTheOneRead() {
        val names = DiskNames(mapOf("Game.zip" to "Game.hdv"))
        assertEquals("Game.hdv", names.of("Game.zip"))
        assertNull(names.of("Other.zip"))
        assertEquals("Game.dsk", names.of("Game.dsk.gz"))
        assertNull(DiskNames.BY_NAME.of("Game.zip"))
    }
}
