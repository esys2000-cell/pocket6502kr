package com.pocket6502.words

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily

/** Drag a saved word at least this far (dp) and let go: it is forgotten. */
private const val FLICK_DP = 36f

/** How far the end of a word too long for its chip fades out. */
private val END_FADE = 16.dp

/**
 * A word to tap, in the bar or on the wheel. A word of yours ([saved]: dashed border)
 * follows the finger and fades; let go [FLICK_DP] or more away (any direction) and it
 * is forgotten ([onForget]).
 * Other words are only tapped.
 * A word wider than [maxWidth] is cut, its end fading out; a tap still gives the whole word.
 */
@Composable
fun WordChip(
    label: String,
    saved: Boolean,
    edge: Color,
    edgeWidth: Dp,
    fontSize: TextUnit,
    padding: PaddingValues,
    minWidth: Dp,
    onTap: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = Dp.Unspecified
) {
    val colors = PocketTheme.colors
    val shape = RoundedCornerShape(if (minWidth > 56.dp) 8.dp else 6.dp)
    val tap by rememberUpdatedState(onTap)
    val forget by rememberUpdatedState(onForget)
    var drag by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = drag.x
                translationY = drag.y
                alpha = (1f - drag.getDistance() / (FLICK_DP.dp.toPx() * 2.5f)).coerceIn(0.25f, 1f)
            }
            .widthIn(min = minWidth, max = maxWidth)
            .clip(shape)
            .background(colors.DarkPanel)
            .drawBehind {
                val w = edgeWidth.toPx()
                val r = shape.topStart.toPx(size, this)
                drawRoundRect(
                    color = edge,
                    topLeft = Offset(w / 2, w / 2),
                    size = size.copy(width = size.width - w, height = size.height - w),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(
                        width = w,
                        pathEffect = if (saved) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx())) else null
                    )
                )
            }
            .pointerInput(saved) {
                val flick = FLICK_DP.dp.toPx()
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var moved = Offset.Zero
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        moved = change.position - down.position
                        if (saved) drag = moved
                        if (!change.pressed) {
                            change.consume()   // the wheel behind must not close on it
                            break
                        }
                        if (saved && moved.getDistance() > slop) change.consume()
                    }
                    drag = Offset.Zero
                    when {
                        saved && moved.getDistance() >= flick -> forget()
                        moved.getDistance() <= slop -> tap()
                    }
                }
            }
            .padding(padding),
        contentAlignment = Alignment.Center
    ) {
        var cut by remember(label) { mutableStateOf(false) }
        Text(
            label,
            color = colors.PhosphorBright,
            fontFamily = Pocket6502FontFamily,
            fontSize = fontSize,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            onTextLayout = { cut = it.hasVisualOverflow },
            modifier = Modifier.drawWithContent {
                drawContent()
                if (cut) {
                    val fade = END_FADE.toPx()
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, colors.DarkPanel), size.width - fade, size.width),
                        topLeft = Offset(size.width - fade, 0f),
                        size = Size(fade, size.height)
                    )
                }
            }
        )
    }
}
