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

/** Where a move goes: the button [button] of row [row]. */
data class DiskRowMove(val row: Int, val button: DiskButton)

/**
 * Where a controller's ▲ ▼ go among one release's disk rows, [rows] their
 * buttons top to bottom: to the row above or below that has any buttons,
 * onto the same button when that row has it, else its first (from D1 to the
 * next disk's D1; from S5D1 onto a 5.25″ disk's row, its ☆ BOOT). Off the
 * first or last row it's null: the focus leaves the rows (the release's
 * ▶ BOOT, the page's actions), and comes into them on a row's first button.
 */
class DiskRowMoves(private val rows: List<List<DiskButton>>) {
    /** ▲ from [button] on row [row]. */
    fun above(row: Int, button: DiskButton): DiskRowMove? = move(row, button, -1)

    /** ▼ from [button] on row [row]. */
    fun below(row: Int, button: DiskButton): DiskRowMove? = move(row, button, +1)

    private fun move(row: Int, button: DiskButton, step: Int): DiskRowMove? {
        // A row with no buttons (a missing disk nowhere to be found) can't take the focus: passed over.
        val to = generateSequence(row + step) { it + step }
            .takeWhile { it in rows.indices }
            .firstOrNull { rows[it].isNotEmpty() } ?: return null
        val buttons = rows[to]
        return DiskRowMove(to, if (button in buttons) button else buttons.first())
    }
}
