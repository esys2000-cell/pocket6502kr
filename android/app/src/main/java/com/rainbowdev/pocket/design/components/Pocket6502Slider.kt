package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.design.theme.PocketTheme

/**
 * The colours of a [Pocket6502Slider]; the disabled ones are used when it's
 * off, the ticks are the step dots on either side of the thumb.
 * [Pocket6502SliderDefaults.colors] gives the theme's.
 */
data class Pocket6502SliderColors(
    val thumb: Color,
    val activeTrack: Color,
    val inactiveTrack: Color,
    val disabledThumb: Color,
    val disabledActiveTrack: Color,
    val disabledInactiveTrack: Color,
    val activeTick: Color,
    val inactiveTick: Color
)

object Pocket6502SliderDefaults {
    /** The theme's slider colours; Material3 1.1's steps are onPrimary / onSurfaceVariant at 38%. */
    @Composable
    fun colors(
        thumb: Color = PocketTheme.colors.PhosphorBright,
        activeTrack: Color = PocketTheme.colors.Phosphor,
        inactiveTrack: Color = PocketTheme.colors.Divider,
        disabledThumb: Color = PocketTheme.colors.PhosphorMuted,
        disabledActiveTrack: Color = PocketTheme.colors.PhosphorMuted,
        disabledInactiveTrack: Color = PocketTheme.colors.Divider,
        activeTick: Color = PocketTheme.colors.Background.copy(alpha = 0.38f),
        inactiveTick: Color = PocketTheme.colors.PhosphorMuted.copy(alpha = 0.38f)
    ) = Pocket6502SliderColors(
        thumb, activeTrack, inactiveTrack, disabledThumb, disabledActiveTrack, disabledInactiveTrack,
        activeTick, inactiveTick
    )
}

/**
 * Material3's slider drawn as it was in Material3 1.1: a round thumb and a
 * thin track, the part past the thumb dim, faint dots for the steps.
 * Material3 1.2+ draws a bar thumb, a thick track with gaps and bright steps.
 * Only the look is ours: the dragging, steps and accessibility are Material3's.
 *
 * Material3 1.1's own slider kept Compose busy while it was on screen, so the
 * app never went idle (the screenshot tour couldn't close it from INPUT →
 * HAPTICS; fixed by the 2026-10 Compose upgrade).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Pocket6502Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: Pocket6502SliderColors = Pocket6502SliderDefaults.colors()
) {
    val interactionSource = remember { MutableInteractionSource() }
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interactionSource,
        steps = steps,
        valueRange = valueRange,
        thumb = { RoundThumb(interactionSource, if (enabled) colors.thumb else colors.disabledThumb, enabled) },
        track = { state -> ThinTrack(state, colors, enabled) }
    )
}

@Composable
private fun RoundThumb(interactionSource: MutableInteractionSource, color: Color, enabled: Boolean) {
    Spacer(
        Modifier
            .size(THUMB_SIZE)
            .indication(interactionSource, ripple(bounded = false, radius = THUMB_RIPPLE_RADIUS))
            .hoverable(interactionSource)
            .shadow(if (enabled) THUMB_ELEVATION else 0.dp, CircleShape, clip = false)
            .background(color, CircleShape)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThinTrack(state: SliderState, colors: Pocket6502SliderColors, enabled: Boolean) {
    val active = if (enabled) colors.activeTrack else colors.disabledActiveTrack
    val inactive = if (enabled) colors.inactiveTrack else colors.disabledInactiveTrack
    val fraction = fractionOf(state.value, state.valueRange)
    val ticks = tickFractions(state.steps)
    Canvas(Modifier.fillMaxWidth().height(TRACK_HEIGHT)) {
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun at(f: Float) = Offset(if (rtl) size.width * (1 - f) else size.width * f, center.y)
        val stroke = TRACK_HEIGHT.toPx()
        drawLine(inactive, at(0f), at(1f), stroke, StrokeCap.Round)
        drawLine(active, at(0f), at(fraction), stroke, StrokeCap.Round)
        if (ticks.isNotEmpty()) {
            val (past, filled) = ticks.partition { it > fraction }
            drawPoints(filled.map(::at), PointMode.Points, colors.activeTick, TICK_SIZE.toPx(), StrokeCap.Round)
            drawPoints(past.map(::at), PointMode.Points, colors.inactiveTick, TICK_SIZE.toPx(), StrokeCap.Round)
        }
    }
}

/** Where [value] sits in [range], 0 to 1. */
internal fun fractionOf(value: Float, range: ClosedFloatingPointRange<Float>): Float {
    val span = range.endInclusive - range.start
    return if (span == 0f) 0f else ((value - range.start) / span).coerceIn(0f, 1f)
}

/** The step dots: [steps] stops between the ends, plus both ends (none for a smooth slider). */
internal fun tickFractions(steps: Int): List<Float> =
    if (steps <= 0) emptyList() else List(steps + 2) { it.toFloat() / (steps + 1) }

// Material3 1.1's sizes (SliderTokens).
private val THUMB_SIZE = 20.dp
private val THUMB_RIPPLE_RADIUS = 20.dp
private val THUMB_ELEVATION = 1.dp
private val TRACK_HEIGHT = 4.dp
private val TICK_SIZE = 2.dp
