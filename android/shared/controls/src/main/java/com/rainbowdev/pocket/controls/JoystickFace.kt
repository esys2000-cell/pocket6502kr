package com.rainbowdev.pocket.controls

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.design.theme.PocketTheme
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * A joystick control as the machine's joystick is ([kind]), the same on the
 * game's strips and in the controls editor. An analogue one is round, its
 * knob where it's pushed, a glow on the rim that way. A digital one is an
 * eight-sided gate with its eight slices marked (wide for up, down, left and
 * right, as [JoystickState.ofAxes] cuts them), the slice [held] lit and the
 * knob in it. The ring in the middle is the dead zone.
 *
 * [knob]: where the knob is, in the stick's radius (−1 to 1 each way, y
 * down); [pressed]: a finger is on it.
 */
@Composable
internal fun JoystickFace(
    kind: JoystickKind,
    deadZone: Float,
    modifier: Modifier = Modifier,
    pressed: Boolean = false,
    knob: Offset = Offset.Zero,
    held: JoystickState = JoystickState.NONE
) {
    val colors = PocketTheme.colors
    Canvas(modifier) {
        val radius = size.minDimension * 0.46f
        val knobRadius = radius * 0.25f
        val knobCenter = center + knob * (size.minDimension * 0.5f * KNOB_REACH)
        val rimColour = if (pressed) colors.Phosphor else colors.PhosphorDim
        val rimStroke = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())

        when (kind) {
            JoystickKind.ANALOGUE -> {
                drawCircle(colors.Panel, radius, center)
                deadZoneRing(radius, deadZone, colors.PhosphorDim.copy(alpha = 0.55f))
                if (pressed) {
                    val angle = Math.toDegrees(atan2(knob.y.toDouble(), knob.x.toDouble())).toFloat()
                    rimArc(radius, angle - 22f, 44f, colors.Phosphor)
                    drawCircle(colors.Phosphor.copy(alpha = 0.10f), radius, center, style = Stroke(10.dp.toPx()))
                }
                drawCircle(rimColour, radius, center, style = rimStroke)
            }
            JoystickKind.DIGITAL -> {
                val gate = gate(radius)
                drawPath(gate, colors.Panel)
                JoystickState.sliceOf(held)?.let { slice ->
                    drawArc(
                        color = colors.Phosphor.copy(alpha = 0.22f),
                        startAngle = slice.start.toFloat(),
                        sweepAngle = slice.width.toFloat(),
                        useCenter = true,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f)
                    )
                }
                JoystickState.EIGHT_WAYS.mapNotNull(JoystickState::sliceOf).forEach { slice ->
                    val edge = Math.toRadians(slice.start)
                    val way = Offset(cos(edge).toFloat(), sin(edge).toFloat())
                    drawLine(
                        colors.PhosphorDim.copy(alpha = 0.35f),
                        center + way * (radius * deadZone.coerceIn(0.05f, 0.95f)),
                        center + way * radius,
                        strokeWidth = 1.dp.toPx()
                    )
                }
                deadZoneRing(radius, deadZone, colors.PhosphorDim.copy(alpha = 0.55f))
                if (pressed) drawPath(gate, colors.Phosphor.copy(alpha = 0.10f), style = Stroke(10.dp.toPx()))
                drawPath(gate, rimColour, style = rimStroke)
            }
        }

        if (pressed) drawCircle(colors.Phosphor.copy(alpha = 0.18f), knobRadius, knobCenter, style = Stroke(10.dp.toPx()))
        drawCircle(if (pressed) colors.ActiveFill else colors.Panel, knobRadius, knobCenter)
        drawCircle(rimColour, knobRadius, knobCenter, style = rimStroke)
    }
}

/** Where a knob held in [directions] sits, in the stick's radius: the middle of their slice, at the edge; the centre for none. */
internal fun knobFor(directions: JoystickState): Offset =
    JoystickState.sliceOf(directions)?.let { Math.toRadians(it.middle) }?.let { Offset(cos(it).toFloat(), sin(it).toFloat()) }
        ?: Offset.Zero

/** How far out the knob goes at the stick's edge, so it stays inside the rim. */
private const val KNOB_REACH = 0.70f

private fun DrawScope.deadZoneRing(radius: Float, deadZone: Float, colour: Color) =
    drawCircle(colour, radius * deadZone.coerceIn(0.05f, 0.95f), center, style = Stroke(1.dp.toPx()))

private fun DrawScope.rimArc(radius: Float, start: Float, sweep: Float, colour: Color) =
    drawArc(
        color = colour,
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(2.dp.toPx())
    )

/** The digital stick's eight-sided gate, a flat side facing each direction, its corners on the circle of [radius]. */
private fun DrawScope.gate(radius: Float): Path = Path().apply {
    (0 until 8).forEach { corner ->
        val angle = Math.toRadians(22.5 + corner * 45.0)
        val point = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
        if (corner == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
    close()
}
