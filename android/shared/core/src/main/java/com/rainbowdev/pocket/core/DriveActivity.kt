package com.rainbowdev.pocket.core

/** What a drive's head is doing. */
enum class DriveStatus { OFF, READING, WRITING }

/** One drive's light on the drive pill. */
data class SlotActivity(
    val status: DriveStatus = DriveStatus.OFF,
    /** Write-protected (only ever true for a drive with a disk in it). */
    val writeProtected: Boolean = false
)

/** The drive pill: each drive's light, and where the active drive's head is. */
data class DriveActivity(
    val slots: Map<SlotId, SlotActivity> = emptyMap(),
    /** The drive whose head the track and side are for; null when none reported. */
    val active: SlotId? = null,
    /** The active drive's head's track, in its machine's numbering; null when its engine doesn't say where the head is. */
    val track: Int? = null,
    /** The active drive's head side on a two-sided 3.5" drive (0/1); null for a 5.25" one. */
    val side: Int? = null
) {
    fun of(drive: SlotId): SlotActivity = slots[drive] ?: SlotActivity()

    fun isProtected(drive: SlotId): Boolean = of(drive).writeProtected

    val anyProtected: Boolean get() = slots.values.any { it.writeProtected }

    /** The active drive's status; OFF when none is active. */
    val activeStatus: DriveStatus get() = active?.let { of(it).status } ?: DriveStatus.OFF

    fun withProtected(drive: SlotId, on: Boolean): DriveActivity =
        copy(slots = slots + (drive to of(drive).copy(writeProtected = on)))

    companion object {
        val IDLE = DriveActivity()
    }
}
