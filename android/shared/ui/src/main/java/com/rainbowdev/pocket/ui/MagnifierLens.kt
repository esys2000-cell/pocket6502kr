package com.rainbowdev.pocket.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.FrameLines
import com.rainbowdev.pocket.design.theme.PocketTheme
import kotlin.math.roundToInt

/** The lens's border, and how round its corners are. */
private val LENS_BORDER = 2.dp
private val LENS_CORNER = 10.dp

/** The lens's controls under it: tabs big enough for a fingertip, a gap between them. */
private val TAB_WIDTH = 48.dp
private val TAB_HEIGHT = 32.dp
private val ZOOM_STEP_WIDTH = 40.dp
private val ZOOM_LABEL_WIDTH = 44.dp
private val ZOOM_WIDTH = ZOOM_STEP_WIDTH * 2 + ZOOM_LABEL_WIDTH
private val CONTROL_GAP = 8.dp
/** The room the controls take: the three side by side between the lens's rounded corners, and their tabs' height with a gap past them. */
private val CONTROLS_WIDTH = LENS_CORNER * 2 + TAB_WIDTH * 2 + ZOOM_WIDTH + CONTROL_GAP * 2
private val CONTROLS_HEIGHT = TAB_HEIGHT + CONTROL_GAP

/**
 * How the lens of [magnifier] is drawn over a picture drawing its lines as
 * [lines] says, or null when there's none: OFF, or [shown] false (nothing
 * running, VIEWPORT resizing).
 */
@Composable
internal fun lensLook(magnifier: MagnifierUi, lines: FrameLines, shown: Boolean): LensLook? {
    if (!magnifier.on || !shown) return null
    val density = LocalDensity.current
    return LensLook(
        zoom = magnifier.zoom,
        place = magnifier.place,
        size = magnifier.size,
        controls = with(density) { LensControlsRoom(CONTROLS_WIDTH.toPx(), CONTROLS_HEIGHT.toPx()) },
        lines = lines,
        borderArgb = PocketTheme.colors.Phosphor.toArgb(),
        borderPx = with(density) { LENS_BORDER.toPx() },
        cornerPx = with(density) { LENS_CORNER.toPx() }
    )
}

/**
 * The lens's three controls (MAGNIFIER_DESIGN.md MG-d, MG-j, MG-l), under
 * it where the hand rests, over it only when the lens is too low for them:
 * the move tab at the left, for the left thumb; − zoom + in the middle; the
 * resize tab at the right, for the right thumb. They're the only touches
 * the lens takes, so on a machine whose picture is the mouse's touchpad, the
 * touchpad loses these spots alone. [picture] is where the frame is drawn
 * ([picturePlacement]); [onTouch] buzzes as one is used.
 */
@Composable
internal fun LensControls(
    picture: Placement,
    look: LensLook,
    magnifier: MagnifierSettingsUi,
    onTouch: () -> Unit
) {
    val geometry = look.on(picture)
    val lens = geometry.lens
    val density = LocalDensity.current
    val tabWidth = with(density) { TAB_WIDTH.toPx() }
    val tabHeight = with(density) { TAB_HEIGHT.toPx() }
    val zoomWidth = with(density) { ZOOM_WIDTH.toPx() }
    val inset = with(density) { LENS_CORNER.toPx() }
    val controls = geometry.controlsPlace(tabHeight, overlap = look.borderPx)
    val below = controls.under
    val y = controls.top
    val shape = if (below) RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    // Each drag follows its own lens, event by event, not the last recomposition's.
    val now by rememberUpdatedState(look)
    val shownOn by rememberUpdatedState(picture)
    val tabsBelow by rememberUpdatedState(below)
    val touched by rememberUpdatedState(onTouch)

    LensTab(x = lens.left + inset, y = y, width = TAB_WIDTH, shape = shape, icon = { gripDots(it) }) {
        var place = now.place
        detectDragGestures(
            onDragStart = { place = now.place; touched() },
            onDragEnd = magnifier::keep,
            onDragCancel = magnifier::keep
        ) { change, amount ->
            change.consume()
            place = now.copy(place = place).on(shownOn).movedBy(amount.x, amount.y)
            magnifier.moveTo(place)
        }
    }
    LensZoomTab(
        x = lens.left + (lens.width - zoomWidth) / 2, y = y, shape = shape, zoom = look.zoom,
        onSmaller = { touched(); magnifier.zoomOut() },
        onBigger = { touched(); magnifier.zoomIn() }
    )
    LensTab(x = lens.left + lens.width - tabWidth - inset, y = y, width = TAB_WIDTH, shape = shape, icon = { resizeArrow(it) }) {
        var size = now.size
        // Which way is "away" is fixed as the drag starts: the tabs may flip over the lens as it grows.
        var awayIsDown = tabsBelow
        detectDragGestures(
            onDragStart = { size = now.size; awayIsDown = tabsBelow; touched() },
            onDragEnd = magnifier::keep,
            onDragCancel = magnifier::keep
        ) { change, amount ->
            change.consume()
            // Away from the lens makes it taller: down when the tabs hung under it, up when over it.
            size = now.copy(size = size).on(shownOn).resizedBy(amount.x, if (awayIsDown) amount.y else -amount.y)
            magnifier.resizeTo(size)
        }
    }
}

/** A tab at ([x], [y]) on the picture, [width] wide, in [shape], with [icon] drawn in its middle, and [drag] its gesture. */
@Composable
private fun LensTab(x: Float, y: Float, width: Dp, shape: Shape, icon: DrawScope.(Color) -> Unit, drag: suspend PointerInputScope.() -> Unit) {
    val colors = PocketTheme.colors
    val iconColor = colors.Panel
    Box(
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(width, TAB_HEIGHT)
            .background(colors.Phosphor, shape)
            .border(1.dp, colors.PhosphorBright, shape)
            .drawBehind { icon(iconColor) }
            .pointerInput(Unit, drag)
    )
}

/** The zoom tab at ([x], [y]): − (smaller), the zoom now, + (bigger); a tap on − or + steps once. */
@Composable
private fun LensZoomTab(x: Float, y: Float, shape: Shape, zoom: LensZoom, onSmaller: () -> Unit, onBigger: () -> Unit) {
    val colors = PocketTheme.colors
    val iconColor = colors.Panel
    val smaller by rememberUpdatedState(onSmaller)
    val bigger by rememberUpdatedState(onBigger)
    Row(
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(ZOOM_WIDTH, TAB_HEIGHT)
            .background(colors.Phosphor, shape)
            .border(1.dp, colors.PhosphorBright, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(ZOOM_STEP_WIDTH, TAB_HEIGHT)
                .drawBehind { zoomSign(iconColor, plus = false) }
                .pointerInput(Unit) { detectTapGestures { smaller() } }
        )
        Box(Modifier.size(ZOOM_LABEL_WIDTH, TAB_HEIGHT), contentAlignment = Alignment.Center) {
            Text(
                zoom.label,
                color = iconColor,
                fontFamily = PocketTheme.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                // Centred on the tab itself, not sitting on the font's baseline.
                style = TextStyle(
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
                )
            )
        }
        Box(
            Modifier.size(ZOOM_STEP_WIDTH, TAB_HEIGHT)
                .drawBehind { zoomSign(iconColor, plus = true) }
                .pointerInput(Unit) { detectTapGestures { bigger() } }
        )
    }
}

/** The move tab's icon: a grip of 2 rows of 3 dots, in the middle. */
private fun DrawScope.gripDots(color: Color) {
    val gap = 6.dp.toPx()
    val radius = 1.75.dp.toPx()
    for (row in 0..1) for (column in -1..1) {
        drawCircle(color, radius, center + Offset(column * gap, (row - 0.5f) * gap))
    }
}

/** The resize tab's icon: a diagonal line from top left to bottom right, with an arrowhead at each end. */
private fun DrawScope.resizeArrow(color: Color) {
    val stroke = 2.dp.toPx()
    val half = 7.dp.toPx()
    val head = 4.dp.toPx()
    val topLeft = center + Offset(-half, -half)
    val bottomRight = center + Offset(half, half)
    drawLine(color, topLeft, bottomRight, stroke, StrokeCap.Round)
    drawLine(color, topLeft, topLeft + Offset(head, 0f), stroke, StrokeCap.Round)
    drawLine(color, topLeft, topLeft + Offset(0f, head), stroke, StrokeCap.Round)
    drawLine(color, bottomRight, bottomRight + Offset(-head, 0f), stroke, StrokeCap.Round)
    drawLine(color, bottomRight, bottomRight + Offset(0f, -head), stroke, StrokeCap.Round)
}

/** − or + in the middle of a zoom step. */
private fun DrawScope.zoomSign(color: Color, plus: Boolean) {
    val stroke = 2.5.dp.toPx()
    val half = 6.dp.toPx()
    drawLine(color, center + Offset(-half, 0f), center + Offset(half, 0f), stroke, StrokeCap.Round)
    if (plus) drawLine(color, center + Offset(0f, -half), center + Offset(0f, half), stroke, StrokeCap.Round)
}
