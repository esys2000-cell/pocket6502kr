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

/** The grip: a tab on the lens's edge, big enough for a fingertip. */
private val GRIP_WIDTH = 48.dp
private val GRIP_HEIGHT = 28.dp

/** How the lens of [magnifier] is drawn, or null when there's none: OFF, or [shown] false (nothing running, VIEWPORT resizing). */
@Composable
internal fun lensLook(magnifier: MagnifierUi, shown: Boolean): LensLook? {
    val zoom = magnifier.zoom?.takeIf { shown } ?: return null
    val density = LocalDensity.current
    return LensLook(
        zoom = zoom,
        place = magnifier.place,
        borderArgb = PocketTheme.colors.Phosphor.toArgb(),
        borderPx = with(density) { LENS_BORDER.toPx() },
        cornerPx = with(density) { LENS_CORNER.toPx() }
    )
}

/**
 * The lens's grip (MAGNIFIER_DESIGN.md MG-d): a tab on its top edge, or on
 * its bottom edge when the lens is at the picture's top. One finger drags
 * the lens; it's the only touch the lens takes, so on a machine whose
 * picture is the mouse's touchpad, the touchpad loses this spot alone.
 * [picture] is where the frame is drawn ([picturePlacement]); [onGrab]
 * buzzes as it's taken.
 */
@Composable
internal fun LensGrip(
    picture: Placement,
    look: LensLook,
    onMove: (LensPlace) -> Unit,
    onDrop: () -> Unit,
    onGrab: () -> Unit
) {
    val lens = LensGeometry(picture, look.zoom, look.place).lens
    val density = LocalDensity.current
    val gripWidth = with(density) { GRIP_WIDTH.toPx() }
    val gripHeight = with(density) { GRIP_HEIGHT.toPx() }
    val above = lens.top - picture.top >= gripHeight
    val x = lens.left + lens.width - gripWidth - with(density) { LENS_CORNER.toPx() }
    val y = if (above) lens.top - gripHeight + look.borderPx else lens.top + lens.height - look.borderPx
    // The drag's place is followed here, event by event, not from the last recomposition.
    val start by rememberUpdatedState(look.place)
    val shownOn by rememberUpdatedState(picture)
    val zoom by rememberUpdatedState(look.zoom)
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onDrop)
    val grab by rememberUpdatedState(onGrab)
    val colors = PocketTheme.colors
    val shape = if (above) RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp) else RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
    Box(
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(GRIP_WIDTH, GRIP_HEIGHT)
            .background(colors.Phosphor, shape)
            .border(1.dp, colors.PhosphorBright, shape)
            .pointerInput(Unit) {
                var place = start
                detectDragGestures(
                    onDragStart = { place = start; grab() },
                    onDragEnd = { drop() },
                    onDragCancel = { drop() }
                ) { change, amount ->
                    change.consume()
                    place = LensGeometry(shownOn, zoom, place).movedBy(amount.x, amount.y)
                    move(place)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text("⠿", color = colors.Panel, fontSize = 18.sp)
    }
}
