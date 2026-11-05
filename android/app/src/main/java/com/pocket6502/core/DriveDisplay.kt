package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager

/**
 * What the drive bar shows: the disk in each drive and its WRITE PROTECT.
 * While a machine runs, the drive-light poll ([MachinePolls]) shows what the
 * drives really do; this fills in between polls and when nothing runs.
 */
class DriveDisplay(
    private val drives: Drives,
    private val ui: UiFeedback,
    /** A machine is running (its poll shows WRITE PROTECT). */
    private val running: () -> Boolean
) {
    /** A disk was put in or taken out: show the drives' disks (a new disk starts without WRITE PROTECT). */
    fun disksChanged() {
        ui.update { it.copy(
            currentDiskPath = drives.fileName(DiskSlotManager.DRIVE_1),
            currentDisk2Path = drives.fileName(DiskSlotManager.DRIVE_2),
            currentHdPath = drives.fileName(DiskSlotManager.DRIVE_HD),
            driveFolderPaths = DRIVES.mapNotNull { d -> drives.folderPath(d)?.let { d to it } }.toMap()
        ) }
        showKeptWriteProtect()
    }

    /**
     * No machine running, so no drive-light poll: the drives show the
     * WRITE PROTECT kept with their disks.
     */
    fun showKeptWriteProtect() {
        if (running()) return
        ui.update { it.copy(diskActivity = it.diskActivity.copy(
            drive1Protected = drives.isWriteProtected(DiskSlotManager.DRIVE_1),
            drive2Protected = drives.isWriteProtected(DiskSlotManager.DRIVE_2)
        )) }
    }

    /** Shows [drive]'s WRITE PROTECT now rather than at the next drive-light poll. */
    fun showWriteProtect(drive: Int, on: Boolean) {
        ui.update { state ->
            val activity = state.diskActivity
            state.copy(
                diskActivity = if (drive == DiskSlotManager.DRIVE_1) activity.copy(drive1Protected = on)
                else activity.copy(drive2Protected = on)
            )
        }
    }

    private companion object {
        val DRIVES = listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD)
    }
}
