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
 * game's strips and in the controls editor: round, with its knob and the
 * dead zone's ring in the middle. An analogue one's knob goes where it's
 * pushed, a glow on the rim that way. A digital one has a compass's eight
 * arrows round its rim, up, down, left and right the bigger (they're the
 * easier to hold, [JoystickState.ofAxes]); the one it pushes ([held]) is lit
 * and the knob sits towards it.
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
        val knobCenter = center + knob * (radius * knobReach(kind))
        val rimColour = if (pressed) colors.Phosphor else colors.PhosphorDim
        val rimStroke = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())

        drawCircle(colors.Panel, radius, center)
        deadZoneRing(radius, deadZone, colors.PhosphorDim.copy(alpha = 0.55f))
        when (kind) {
            JoystickKind.ANALOGUE -> if (pressed) {
                val angle = Math.toDegrees(atan2(knob.y.toDouble(), knob.x.toDouble())).toFloat()
                rimArc(radius, angle - 22f, 44f, colors.Phosphor)
            }
            JoystickKind.DIGITAL -> JoystickState.EIGHT_WAYS.forEach { way ->
                val lit = way == held
                compassArrow(
                    radius = radius,
                    degrees = requireNotNull(JoystickState.degreesOf(way)),
                    straight = way in STRAIGHT_WAYS,
                    colour = if (lit) colors.Phosphor else colors.PhosphorDim.copy(alpha = 0.6f)
                )
            }
        }
        if (pressed) drawCircle(colors.Phosphor.copy(alpha = 0.10f), radius, center, style = Stroke(10.dp.toPx()))
        drawCircle(rimColour, radius, center, style = rimStroke)

        if (pressed) drawCircle(colors.Phosphor.copy(alpha = 0.18f), knobRadius, knobCenter, style = Stroke(10.dp.toPx()))
        drawCircle(if (pressed) colors.ActiveFill else colors.Panel, knobRadius, knobCenter)
        drawCircle(rimColour, knobRadius, knobCenter, style = rimStroke)
    }
}

/** Where a knob held in [directions] sits, in the stick's radius: towards them, at the edge; the centre for none. */
internal fun knobFor(directions: JoystickState): Offset =
    JoystickState.degreesOf(directions)?.let(Math::toRadians)?.let { Offset(cos(it).toFloat(), sin(it).toFloat()) }
        ?: Offset.Zero

/**
 * How far out the knob goes, in the rim's radius: an analogue one's to just
 * inside the rim; a digital one's short of the arrows, so the lit one shows.
 */
private fun knobReach(kind: JoystickKind): Float = when (kind) {
    JoystickKind.ANALOGUE -> 0.76f
    JoystickKind.DIGITAL -> 0.40f
}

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

/** Up, down, left and right: a compass's main points, drawn bigger. */
private val STRAIGHT_WAYS = setOf(JoystickState.UP, JoystickState.DOWN, JoystickState.LEFT, JoystickState.RIGHT)

/** A compass arrow just inside the rim, pointing out at [degrees] (clockwise from right, y down). */
private fun DrawScope.compassArrow(radius: Float, degrees: Double, straight: Boolean, colour: Color) {
    val length = radius * (if (straight) 0.20f else 0.13f)
    val halfWidth = radius * (if (straight) 0.10f else 0.065f)
    val angle = Math.toRadians(degrees)
    val out = Offset(cos(angle).toFloat(), sin(angle).toFloat())
    val across = Offset(-out.y, out.x)
    val tip = center + out * (radius * 0.90f)
    val base = tip - out * length
    drawPath(
        Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(base.x + across.x * halfWidth, base.y + across.y * halfWidth)
            lineTo(base.x - across.x * halfWidth, base.y - across.y * halfWidth)
            close()
        },
        colour
    )
}
