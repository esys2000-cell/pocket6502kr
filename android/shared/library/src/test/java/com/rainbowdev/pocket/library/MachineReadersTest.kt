package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

/** Every machine's disk readers, a game asking only its own ([MachineReaders]). */
class MachineReadersTest {
    // The Kit reads no disks; the Orb reads .dsk and .gdk.
    private val kitReadsNone = ProgramReaders(emptyList())
    private val machines = MachineReaders(listOf(
        MachineReaders.Family(OrbModel.CATALOG.groups, ORB_READERS),
        MachineReaders.Family(KitModel.CATALOG.groups, kitReadsNone)
    ))

    @Test
    fun aGameGetsItsOwnMachinesReaders() {
        assertSame(ORB_READERS, machines.of(OrbModel.MARK_GROUP))
        assertSame(ORB_READERS, machines.of(OrbModel.GRAND_GROUP))
        assertSame(kitReadsNone, machines.of(KitModel.CATALOG.gamesGroup))
    }

    @Test
    fun anotherMachinesDiskSystemNeverReadsAGamesFile() {
        // An Orb disk's extension on a Kit game's card: not the Orb's to read, or to name.
        val kit = machines.of(KitModel.CATALOG.gamesGroup)
        assertNull(kit.forDisk("Pack.dsk"))
        assertNull(kit.reads)
    }

    @Test
    fun aSavedStartIsKeptWhenSomeMachineReadsItsDiskAndStartsItsType() {
        assertSame(OrbPrograms, machines.startingReader("atom.dsk", FileType("A")))
        assertNull("sound never starts", machines.startingReader("atom.dsk", FileType("S")))
        assertNull("no machine reads it", machines.startingReader("atom.tap", FileType("A")))
    }

    @Test
    fun twoFamiliesCantShareAGroup() {
        assertThrows(IllegalArgumentException::class.java) {
            MachineReaders(listOf(MachineReaders.Family(OrbModel.CATALOG.groups, ORB_READERS), MachineReaders.Family(OrbModel.CATALOG.groups, KIT_READERS)))
        }
    }
}
