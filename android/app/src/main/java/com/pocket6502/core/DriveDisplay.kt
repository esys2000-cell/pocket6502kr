package com.pocket6502.core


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
            currentDiskPath = drives.fileName(AppleSlots.D1.id),
            currentDisk2Path = drives.fileName(AppleSlots.D2.id),
            currentHdPath = drives.fileName(AppleSlots.HD.id),
            driveFolderPaths = drives.slots.mapNotNull { s -> drives.folderPath(s.id)?.let { s.id to it } }.toMap()
        ) }
        showKeptWriteProtect()
    }

    /**
     * No machine running, so no drive-light poll: the drives show the
     * WRITE PROTECT kept with their disks.
     */
    fun showKeptWriteProtect() {
        if (running()) return
        ui.update { state ->
            val kept = drives.slots.filter { it.kind == MediaKind.FLOPPY }
                .fold(state.diskActivity) { activity, slot -> activity.withProtected(slot.id, drives.isWriteProtected(slot.id)) }
            state.copy(diskActivity = kept)
        }
    }

    /** Shows [drive]'s WRITE PROTECT now rather than at the next drive-light poll. */
    fun showWriteProtect(drive: SlotId, on: Boolean) {
        ui.update { it.copy(diskActivity = it.diskActivity.withProtected(drive, on)) }
    }
}
