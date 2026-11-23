package com.rainbowdev.pocket.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget

/**
 * Where HOLD TO SELECT points on the grid and the file list: a still spot
 * one card or one row big, where the first card or row you can hold sits
 * with the grid or list scrolled to the top. It doesn't scroll, so the hint
 * stays put while cards and rows slide under it (HINTS_DESIGN.md). Placed
 * in a box over the grid or list, at its top-left.
 * [spot]: null when there's none (nothing to hold in view, or something's
 * already selected), so no hint.
 */
@Composable
internal fun HoldHintSpot(target: HintTarget, spot: HoldSpot?) {
    if (spot == null) return
    val size = with(LocalDensity.current) { DpSize(spot.size.width.toDp(), spot.size.height.toDp()) }
    Box(Modifier.offset { spot.offset }.size(size).hintTarget(target))
}

/** The hold spot's place ([offset] from the grid's or list's top-left) and [size], in pixels. */
internal data class HoldSpot(val offset: IntOffset, val size: IntSize) {
    companion object {
        /**
         * The spot for the first card or row you can hold, [index] places in
         * (1 after "..", else 0) of a grid [columns] wide (1 for a list),
         * every card or row [item] big with [gap] pixels between them.
         */
        fun at(index: Int, columns: Int, item: IntSize, gap: Int) = HoldSpot(
            offset = IntOffset((index % columns) * (item.width + gap), (index / columns) * (item.height + gap)),
            size = item
        )
    }
}
