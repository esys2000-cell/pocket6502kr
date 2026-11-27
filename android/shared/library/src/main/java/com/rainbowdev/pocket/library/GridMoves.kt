package com.rainbowdev.pocket.library

/** A d-pad step the library's grid takes itself: up or down a row. */
enum class GridStep { UP, DOWN }

/**
 * Where a controller's ▲ ▼ go in a grid of [count] tiles, [columns] a row,
 * filled row by row: the same column, one row up or down, as on a games
 * console (DOWN to the last tile when the row below is short of it). Off
 * the top or bottom row it's null: the screen's TAB order takes over, as
 * it does for ◀ ▶ (the tile before or after). TAB order alone would make
 * ▼ the next tile in the row, as ▶ is.
 */
class GridMoves(private val columns: Int, private val count: Int) {
    init {
        require(columns > 0) { "a grid has at least one column" }
    }

    /** The tile [step] goes to from tile [from], or null to leave it to the TAB order. */
    fun from(from: Int, step: GridStep): Int? {
        if (from !in 0 until count) return null
        return when (step) {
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
