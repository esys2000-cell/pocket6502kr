package com.rainbowdev.pocket.controls

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

// The editor's pinch to resize: across makes a control wider, up and down
// taller, diagonally both. Round controls grow evenly.

/** One pinch step changes a size by at most this factor, so a jumpy reading can't leap. */
private val STEP = 0.8f..1.2f

/**
 * How far the fingers spread in each direction since the last reading: x
 * across, y up and down (1 = unchanged). A direction they were barely apart
 * in (under [minSpreadPx]) stays at 1, so a pinch straight across doesn't
 * change the height.
 */
internal fun pinchStretch(before: List<Offset>, after: List<Offset>, minSpreadPx: Float): Offset {
    if (before.size < 2 || before.size != after.size) return Offset(1f, 1f)
    fun spread(points: List<Offset>, axis: (Offset) -> Float): Float {
        val centre = points.map(axis).average().toFloat()
        return points.map { abs(axis(it) - centre) }.average().toFloat()
    }
    fun ratio(axis: (Offset) -> Float): Float {
        val was = spread(before, axis)
        return if (was < minSpreadPx) 1f else spread(after, axis) / was
    }
    return Offset(ratio { it.x }, ratio { it.y })
}

/**
 * These bounds after one pinch step, kept about their centre and inside the
 * [canvasWidth] × [canvasHeight] strip, within [type]'s sizes. Round
 * controls grow by [zoom] (the fingers' spread overall); the others by
 * [stretch] in each direction.
 */
internal fun LogicalBounds.pinched(
    type: CustomControlType,
    zoom: Float,
    stretch: Offset,
    canvasWidth: Float,
    canvasHeight: Float
): LogicalBounds {
    val (growX, growY) = if (type.round) zoom to zoom else stretch.x to stretch.y
    if (!growX.isFinite() || !growY.isFinite()) return this
    val newWidth = (width * growX.coerceIn(STEP)).coerceIn(type.widths).coerceAtMost(canvasWidth)
    val newHeight = if (type.round) {
        newWidth
    } else {
        (height * growY.coerceIn(STEP)).coerceIn(type.heights).coerceAtMost(canvasHeight)
    }
    return LogicalBounds(
        x = (x + width / 2f - newWidth / 2f).coerceIn(0f, canvasWidth - newWidth),
        y = (y + height / 2f - newHeight / 2f).coerceIn(0f, canvasHeight - newHeight),
        width = newWidth,
        height = newHeight
    )
}
