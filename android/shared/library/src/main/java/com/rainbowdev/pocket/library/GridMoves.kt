package com.rainbowdev.pocket.library

/** A d-pad direction, as the library's grid moves by it. */
enum class GridStep { UP, DOWN, LEFT, RIGHT }

/**
 * Where a controller's d-pad goes in a grid of [count] tiles, [columns] a
 * row, filled row by row: straight lines, as on a games console. UP and
 * DOWN keep the column (DOWN to the last tile when the row below is short
 * of it); LEFT and RIGHT go to the tile beside. Off the grid's edge it's
 * null: the focus leaves the grid, to what's beside it (the drive panel,
 * the top bar). Compose's own search picks the nearest tile by distance,
 * which drifts across columns when tiles differ in height.
 */
class GridMoves(private val columns: Int, private val count: Int) {
    init {
        require(columns > 0) { "a grid has at least one column" }
    }

    /** The tile [step] goes to from tile [from], or null to leave the grid. */
    fun from(from: Int, step: GridStep): Int? {
        if (from !in 0 until count) return null
        val column = from % columns
        return when (step) {
            GridStep.LEFT -> if (column == 0) null else from - 1
            GridStep.RIGHT -> if (column == columns - 1 || from == count - 1) null else from + 1
            GridStep.UP -> (from - columns).takeIf { it >= 0 }
            GridStep.DOWN -> {
                val below = from + columns
                val nextRowStart = (from / columns + 1) * columns
                when {
                    below < count -> below
                    nextRowStart < count -> count - 1
                    else -> null
                }
            }
        }
    }
}
