package com.rainbowdev.pocket.library

/** Where a move goes: the button [button] of row [row]. */
data class TableMove<B>(val row: Int, val button: B)

/**
 * Where a controller's ▲ ▼ go among rows of buttons that differ but line up
 * as a table (a game's disk rows; PROGRAMS' programs), [rows] their buttons
 * top to bottom, each named by what it does ([DiskButton], a program's ▲):
 * to the row above or below that has any buttons, onto the same button when
 * that row has it, else its first (from D1 to the next disk's D1; from
 * S5D1 onto a 5.25″ disk's row, its ☆ BOOT). Off the first or last row it's
 * null: the focus leaves the rows (the release's ▶ BOOT, the page's
 * actions), and comes into them on a row's first button.
 */
class TableMoves<B>(private val rows: List<List<B>>) {
    /** ▲ from [button] on row [row]. */
    fun above(row: Int, button: B): TableMove<B>? = move(row, button, -1)

    /** ▼ from [button] on row [row]. */
    fun below(row: Int, button: B): TableMove<B>? = move(row, button, +1)

    private fun move(row: Int, button: B, step: Int): TableMove<B>? {
        // A row with no buttons (a missing disk nowhere to be found) can't take the focus: passed over.
        val to = generateSequence(row + step) { it + step }
            .takeWhile { it in rows.indices }
            .firstOrNull { rows[it].isNotEmpty() } ?: return null
        val buttons = rows[to]
        return TableMove(to, if (button in buttons) button else buttons.first())
    }
}
