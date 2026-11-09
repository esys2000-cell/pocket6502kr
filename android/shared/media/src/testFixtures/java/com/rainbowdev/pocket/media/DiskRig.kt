package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.EngineRig
import com.rainbowdev.pocket.core.FakeBootRoms
import com.rainbowdev.pocket.core.MachineUi
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.orbMachineUi
import kotlinx.coroutines.Dispatchers

/**
 * Core's [EngineRig] with the drives as the ViewModel wires them: [FakeDrives]
 * with [slots] (the Orb's unless given), what they show, the disk
 * operations, and the ROM side a disk can need. File work runs in place.
 */
open class DiskRig(
    machineUi: MachineUi = orbMachineUi(),
    slots: List<MediaSlot> = OrbSlots.ALL
) : EngineRig(machineUi) {
    val drives = FakeDrives(slots)
    val drivesUi = ScreenPart.of(DrivesUi())
    val display = DriveDisplay(drives, drivesUi) { machine.alive }
    val roms = FakeBootRoms()
    val disks = DiskOperations(machine, drives, { this.machineUi.current.model }, ui, display, roms, AppLog.NONE, Dispatchers.Unconfined)

    /** A file in the user's disk folder. */
    fun userFile(name: String) = "content://games/$name".also { drives.userFiles += it }
}
