package com.rainbowdev.pocket.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.design.theme.PocketTheme
import kotlin.math.roundToInt

/** The lens's border, and how round its corners are. */
private val LENS_BORDER = 2.dp
private val LENS_CORNER = 10.dp

/** The move tab, under the lens, and the resize handle on its corner: each big enough for a fingertip. */
private val TAB_WIDTH = 48.dp
private val TAB_HEIGHT = 28.dp
private val CORNER_HANDLE = 40.dp

/** How the lens of [magnifier] is drawn, or null when there's none: OFF, or [shown] false (nothing running, VIEWPORT resizing). */
@Composable
internal fun lensLook(magnifier: MagnifierUi, shown: Boolean): LensLook? {
    val zoom = magnifier.zoom?.takeIf { shown } ?: return null
    val density = LocalDensity.current
    return LensLook(
        zoom = zoom,
        place = magnifier.place,
        size = magnifier.size,
        borderArgb = PocketTheme.colors.Phosphor.toArgb(),
        borderPx = with(density) { LENS_BORDER.toPx() },
        cornerPx = with(density) { LENS_CORNER.toPx() }
    )
}

/**
 * The lens's two controls (MAGNIFIER_DESIGN.md MG-d, MG-j), one for each
 * thumb: the move tab, centred under the lens, and the resize handle on its
 * bottom-right corner. They sit under the lens, where the hand rests, and
 * go over it (the handle to its top-right corner) only when the lens is too
 * low for them. They're the only touches the lens takes, so on a machine whose picture is the mouse's touchpad, the
 * touchpad loses these two spots alone. [picture] is where the frame is
 * drawn ([picturePlacement]); [onGrab] buzzes as either is taken.
 */
@Composable
internal fun LensTabs(
    picture: Placement,
    look: LensLook,
    onMove: (LensPlace) -> Unit,
    onResize: (LensSize) -> Unit,
    onDrop: () -> Unit,
    onGrab: () -> Unit
) {
    val geometry = look.on(picture)
    val lens = geometry.lens
    val density = LocalDensity.current
    val tabWidth = with(density) { TAB_WIDTH.toPx() }
    val tabHeight = with(density) { TAB_HEIGHT.toPx() }
    val below = geometry.roomBelow >= tabHeight
    val y = if (below) lens.top + lens.height - look.borderPx else lens.top - tabHeight + look.borderPx
    // Each drag follows its own lens, event by event, not the last recomposition's.
    val now by rememberUpdatedState(look)
    val shownOn by rememberUpdatedState(picture)
    val tabsBelow by rememberUpdatedState(below)
    val move by rememberUpdatedState(onMove)
    val resize by rememberUpdatedState(onResize)
    val drop by rememberUpdatedState(onDrop)
    val grab by rememberUpdatedState(onGrab)
    // The move tab: centred under the lens (over it when the lens is low).
    LensControl(
        x = lens.left + (lens.width - tabWidth) / 2, y = y,
        width = TAB_WIDTH, height = TAB_HEIGHT,
        shape = if (below) RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        icon = { color -> gripDots(color) }
    ) {
        var place = now.place
        detectDragGestures(
            onDragStart = { place = now.place; grab() },
            onDragEnd = { drop() },
            onDragCancel = { drop() }
        ) { change, amount ->
            change.consume()
            place = now.copy(place = place).on(shownOn).movedBy(amount.x, amount.y)
            move(place)
        }
    }
    // The resize handle: on the lens's corner on the tabs' side, kept on the picture.
    val corner = with(density) { CORNER_HANDLE.toPx() }
    val cornerY = (if (below) lens.top + lens.height else lens.top) - corner / 2
    LensControl(
        x = (lens.left + lens.width - corner / 2).coerceAtMost(picture.left + picture.width - corner),
        y = cornerY.coerceIn(picture.top, picture.top + picture.height - corner),
        width = CORNER_HANDLE, height = CORNER_HANDLE,
        shape = RoundedCornerShape(8.dp),
        icon = { color -> cornerLines(color, below) }
    ) {
        var size = now.size
        // Which way is "away" is fixed as the drag starts: the tabs may flip over the lens as it grows.
        var awayIsDown = tabsBelow
        detectDragGestures(
            onDragStart = { size = now.size; awayIsDown = tabsBelow; grab() },
            onDragEnd = { drop() },
            onDragCancel = { drop() }
        ) { change, amount ->
            change.consume()
            // Away from the lens makes it taller: down when the tabs hung under it, up when over it.
            size = now.copy(size = size).on(shownOn).resizedBy(amount.x, if (awayIsDown) amount.y else -amount.y)
            resize(size)
        }
    }
}

/**
 * One of the lens's controls at ([x], [y]) on the picture: [width] ×
 * [height], in [shape], with [icon] drawn in its middle, and [drag] its
 * gesture.
 */
@Composable
private fun LensControl(
    x: Float,
    y: Float,
    width: Dp,
    height: Dp,
    shape: Shape,
    icon: DrawScope.(Color) -> Unit,
    drag: suspend PointerInputScope.() -> Unit
) {
    val colors = PocketTheme.colors
    val iconColor = colors.Panel
    Box(
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(width, height)
            .background(colors.Phosphor, shape)
            .border(1.dp, colors.PhosphorBright, shape)
            .drawBehind { icon(iconColor) }
            .pointerInput(Unit, drag)
    )
}

/** The move tab's icon: a grip of 2 rows of 3 dots, in the middle. */
private fun DrawScope.gripDots(color: Color) {
    val gap = 6.dp.toPx()
    val radius = 1.75.dp.toPx()
    for (row in 0..1) for (column in -1..1) {
        drawCircle(color, radius, center + Offset(column * gap, (row - 0.5f) * gap))
    }
}

/** The resize handle's icon: three diagonal lines in the corner it resizes from, bottom right ([below]) or top right. */
private fun DrawScope.cornerLines(color: Color, below: Boolean) {
    val stroke = 2.dp.toPx()
    val reach = size.minDimension * 0.6f
    val inset = size.minDimension * 0.22f
    val right = size.width - inset
    val edge = if (below) size.height - inset else inset
    val towardsLens = if (below) -1f else 1f
    for (line in 1..3) {
        val length = reach * line / 3
        drawLine(color, Offset(right - length, edge), Offset(right, edge + towardsLens * length), stroke, StrokeCap.Round)
    }
}
