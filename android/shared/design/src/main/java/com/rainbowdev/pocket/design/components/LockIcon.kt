package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/**
 * A padlock, [size] square: shut when [locked], else open (its shackle
 * raised, one side free). Drawn, not a font glyph or Material icon: the
 * Apple font has no 🔒, and Material's core icons have a shut lock only.
 */
@Composable
fun LockIcon(locked: Boolean, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawLock(locked, color) }
}

private fun DrawScope.drawLock(locked: Boolean, color: Color) {
    val s = size.minDimension
    val line = s * 0.13f
    // The body: the lower half, filled.
    val bodyTop = s * 0.46f
    drawRoundRect(
        color = color,
        topLeft = Offset(s * 0.14f, bodyTop),
        size = Size(s * 0.72f, s - bodyTop),
        cornerRadius = CornerRadius(s * 0.1f)
    )
    // The shackle: an arch whose legs go into the body. Open, it's raised
    // and its right leg stops short of the body.
    val radius = s * 0.22f
    val cx = s / 2
    val lift = if (locked) 0f else s * 0.12f
    val archY = s * 0.06f + line / 2 + radius - lift
    val shackle = Path().apply {
        moveTo(cx - radius, bodyTop)
        lineTo(cx - radius, archY)
        arcTo(Rect(cx - radius, archY - radius, cx + radius, archY + radius), 180f, 180f, false)
        lineTo(cx + radius, if (locked) bodyTop else archY + s * 0.06f)
    }
    drawPath(shackle, color, style = Stroke(width = line, cap = StrokeCap.Butt))
}
