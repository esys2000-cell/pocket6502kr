package com.pocket6502.words

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The word wheel (the wheel button in the bar, [WheelIcon]), over the picture: the
 * predicted words spaced evenly round an oval (as wide as the picture allows), the best at
 * the top, then clockwise. Tap a word to put it in the line; tap the middle
 * or outside to close. It follows the keys: press on and its words change. Your own
 * words are dashed: flick one away to forget it.
 * Shows nothing when closed, or when no word fits.
 */
@Composable
fun WordWheel(words: WordsInput, onHaptic: () -> Unit, modifier: Modifier = Modifier) {
    val ring = words.wheelWords
    if (ring.isEmpty()) return
    val noRipple = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = noRipple, indication = null) { words.closeWheel() }
    ) {
        // An oval: the picture is wider than tall, and words are wider than tall too.
        val rx = maxWidth * 0.34f
        val ry = maxHeight * 0.36f
        val cx = maxWidth / 2
        val cy = maxHeight / 2
        // FLICK TO FORGET points at your first word in the bar; this one when the bar has none.
        val flickTarget = ring.firstOrNull(words::isSaved)?.takeIf { it !in words.suggestions }
        ring.forEachIndexed { i, word ->
            // However many words fit: evenly round the ring, no empty places.
            val angle = Math.toRadians(i * 360.0 / ring.size - 90.0)
            WordChip(
                label = word.uppercase(),
                saved = words.isSaved(word),
                edge = PocketTheme.colors.Phosphor,
                edgeWidth = if (i == 0) 2.dp else 1.dp,
                fontSize = 15.sp,
                padding = PaddingValues(10.dp),
                minWidth = 64.dp,
                onTap = { onHaptic(); words.pick(word) },
                onForget = { onHaptic(); words.forget(word) },
                modifier = Modifier.centredAt(cx + rx * cos(angle).toFloat(), cy + ry * sin(angle).toFloat())
                    .hintTarget(HintTarget.WORDS_SAVED_WORD, enabled = word == flickTarget)
            )
        }
        Box(
            Modifier
                .centredAt(cx, cy)
                .size(44.dp)
                .clip(CircleShape)
                .background(PocketTheme.colors.DarkPanel)
                .border(1.dp, PocketTheme.colors.BorderMuted, CircleShape)
                .clickable { words.closeWheel() },
            contentAlignment = Alignment.Center
        ) {
            Text("×", color = PocketTheme.colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 18.sp)
        }
    }
}

/** Places the element with its middle at [x], [y] of the parent (kept inside it). */
private fun Modifier.centredAt(x: Dp, y: Dp) = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(constraints.maxWidth, constraints.maxHeight) {
        val left = (x.toPx() - p.width / 2f).roundToInt().coerceIn(0, (constraints.maxWidth - p.width).coerceAtLeast(0))
        val top = (y.toPx() - p.height / 2f).roundToInt().coerceIn(0, (constraints.maxHeight - p.height).coerceAtLeast(0))
        p.place(left, top)
    }
}

/**
 * The bar's button for the word wheel: 8 dots round a ring, drawn (not a word, so it
 * doesn't look like one of the words to tap). Lit while the wheel is open.
 */
@Composable
fun WheelIcon(open: Boolean, modifier: Modifier = Modifier) {
    val color = if (open) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor
    Canvas(modifier.size(22.dp)) {
        val r = size.minDimension / 2
        val dot = r * 0.17f
        val orbit = r - dot
        for (i in 0 until WordsInput.WHEEL_SIZE) {
            val a = Math.toRadians(i * 45.0 - 90.0)
            drawCircle(
                color = if (i == 0) color else color.copy(alpha = 0.75f),
                radius = if (i == 0) dot * 1.35f else dot,
                center = Offset(center.x + orbit * cos(a).toFloat(), center.y + orbit * sin(a).toFloat())
            )
        }
        drawCircle(color = color, radius = dot * 0.9f, center = center, style = if (open) Fill else Stroke(width = dot * 0.6f))
    }
}
