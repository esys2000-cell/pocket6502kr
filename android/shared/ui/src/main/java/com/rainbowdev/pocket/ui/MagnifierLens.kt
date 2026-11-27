package com.rainbowdev.pocket.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme
import kotlin.math.roundToInt

/** The lens's border, and how round its corners are. */
private val LENS_BORDER = 2.dp
private val LENS_CORNER = 10.dp

/** The grip and the handle: tabs on the lens's edge, each big enough for a fingertip. */
private val TAB_WIDTH = 48.dp
private val TAB_HEIGHT = 28.dp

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
 * The lens's two tabs (MAGNIFIER_DESIGN.md MG-d, MG-j): the grip (⠿) at
 * the left, which moves it, and the handle (⤡) at the right, which resizes
 * it. They hang under the lens, where the hand rests, and go over it only
 * when the lens is too low for them. They're the only touches the lens
 * takes, so on a machine whose picture is the mouse's touchpad, the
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
    val inset = with(density) { LENS_CORNER.toPx() }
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
    LensTab("⠿", x = lens.left + inset, y = y, below = below) {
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
    LensTab("⤡", x = lens.left + lens.width - tabWidth - inset, y = y, below = below) {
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

/** One of the lens's tabs, showing [symbol], at ([x], [y]) on the picture; rounded on the side away from the lens. */
@Composable
private fun LensTab(symbol: String, x: Float, y: Float, below: Boolean, drag: suspend PointerInputScope.() -> Unit) {
    val colors = PocketTheme.colors
    val shape = if (below) RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    Box(
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(TAB_WIDTH, TAB_HEIGHT)
            .background(colors.Phosphor, shape)
            .border(1.dp, colors.PhosphorBright, shape)
            .pointerInput(Unit, drag),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = colors.Panel, fontSize = 18.sp)
    }
}
