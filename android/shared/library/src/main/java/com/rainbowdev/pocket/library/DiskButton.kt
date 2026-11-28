package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.SlotId

/**
 * A button on a game page's disk row, by what it does rather than where it
 * sits: rows differ (a row has only the drives that take its file, no
 * ☆ BOOT on an extra, nothing but its name on a missing disk), so a
 * controller's ▲ ▼ keep to the same button, not the same position.
 */
sealed interface DiskButton {
    /** ☆ BOOT or ★ BOOT: makes it the disk ▶ BOOT starts. */
    data object Boot : DiskButton

    /** The button of drive [slot]: puts the disk in, or takes it out. */
    data class Drive(val slot: SlotId) : DiskButton

    /** MOVE TO TITLE. */
    data object Move : DiskButton

    companion object {
        /**
         * The buttons a disk's row shows, left to right: ☆ BOOT when it can
         * be the boot disk, a button for each of [drives] (those that take it,
         * when it can be reached), MOVE TO TITLE when it's in the folder.
         */
        fun of(bootable: Boolean, drives: List<SlotId>, present: Boolean): List<DiskButton> =
            listOfNotNull(Boot.takeIf { bootable }) + drives.map(::Drive) + listOfNotNull(Move.takeIf { present })
    }
}
