package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.DriveActivity
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachinePolls
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId

/** The drive bar: the disk in each of every family's drives, where it sits in the disk folder, and the lights. */
data class DrivesUi(
    /** The name of the disk in each drive that has one. */
    val media: Map<SlotId, String> = emptyMap(),
    /** Where each drive's disk sits in the disk folder ("Games/x.dsk"), by drive, when known. */
    val driveFolderPaths: Map<SlotId, String> = emptyMap(),
    val diskActivity: DriveActivity = DriveActivity.IDLE
) {
    /** The name of the disk in [drive], or null when it's empty. */
    fun diskIn(drive: SlotId): String? = media[drive]

    /** One of [model]'s own drives has a disk; another family's don't count. */
    fun anyDiskIn(model: MachineModel): Boolean = model.slots.any { !media[it.id].isNullOrEmpty() }
}

/**
 * What the drive bar shows ([DrivesUi]): the disk in each drive and its
 * WRITE PROTECT. While a machine runs, the drive-light poll
 * ([MachinePolls]) shows what the drives really do ([showActivity]); this
 * fills in between polls and when nothing runs.
 */
class DriveDisplay(
    private val drives: Drives,
    private val shown: ScreenPart<DrivesUi>,
    /** A machine is running (its poll shows WRITE PROTECT). */
    private val running: () -> Boolean
) {
    /** One of [model]'s own drives shows a disk. */
    fun anyDiskIn(model: MachineModel): Boolean = shown.current.anyDiskIn(model)

    /** A disk was put in or taken out: show the drives' disks (a new disk starts without WRITE PROTECT). */
    fun disksChanged() {
        shown.update { it.copy(
            media = drives.slots.mapNotNull { s -> drives.fileName(s.id)?.let { s.id to it } }.toMap(),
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
        shown.update { state ->
            val kept = drives.slots.filter { it.takesWriteProtect }
                .fold(state.diskActivity) { activity, slot -> activity.withProtected(slot.id, drives.isWriteProtected(slot.id)) }
            state.copy(diskActivity = kept)
        }
    }

    /** Shows [drive]'s WRITE PROTECT now rather than at the next drive-light poll. */
    fun showWriteProtect(drive: SlotId, on: Boolean) {
        shown.update { it.copy(diskActivity = it.diskActivity.withProtected(drive, on)) }
    }

    /** What the drive-light poll read from the running machine. */
    fun showActivity(activity: DriveActivity) {
        shown.update { it.copy(diskActivity = activity) }
    }
}
