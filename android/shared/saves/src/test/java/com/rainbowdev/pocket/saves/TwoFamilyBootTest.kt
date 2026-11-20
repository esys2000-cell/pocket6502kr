package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.switchedTo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlinx.coroutines.runBlocking

/** The Orb's and the Kit's drives side by side, as in an app with both: the Kit runs. */
class TwoFamilyBootTest {
    private val rig = MachineRig(slots = OrbSlots.ALL + KitSlots.ALL)
    private val drives = rig.drives
    private val boot = rig.boot
    private val cartridge = KitSlots.CARTRIDGE.id

    init {
        rig.machineUi.update { it.switchedTo(KitModel.ONE) }
    }

    @After
    fun tearDown() = rig.close()

    @Test
    fun aMachineStartsAndChecksRomsForItsOwnDrivesOnly() = runBlocking {
        drives.insert(HD, "Total Replay.hdv")
        drives.insert(D1, "Karateka.dsk")
        drives.setWriteProtected(D1, true)
        drives.insert(cartridge, "Blocks.kit")
        assertEquals(emptyList<String>(), boot.bootFromDrives())
        assertEquals(setOf(cartridge), rig.engine.lastStart?.media?.keys)
        assertEquals(emptyList<MediaSlot>(), rig.engine.lastStart?.protectedSlots)
        assertEquals(setOf(setOf(cartridge)), rig.roms.mediaChecked.toSet())
        assertEquals("Blocks.kit", rig.running.current?.bootDisk)
        // The Orb's disks wait in its drives.
        assertEquals("Karateka.dsk", drives.fileName(D1))
    }

    @Test
    fun anotherFamilysDisksAreNothingToBoot() {
        drives.insert(HD, "Total Replay.hdv")
        drives.insert(D1, "Karateka.dsk")
        assertNull(boot.gameFromDrives())
    }
}
