package com.rainbowdev.pocket.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

// The game picture's resize controls (pinch to resize): FIT, and the padlock that ends it.

/** A small labelled button over the game picture. */
@Composable
fun ViewportControlButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(PocketTheme.colors.Panel)
            .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(4.dp))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = PocketTheme.colors.Phosphor,
            fontSize = 9.sp,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold
        )
    }
}

/** What screen readers (and the phone checks) call the padlock; its state says locked or unlocked. */
const val VIEWPORT_LOCK = "Viewport lock"

/** The padlock: closed while [locked], open (amber) while not. */
@Composable
fun ViewportLockControl(locked: Boolean, onClick: () -> Unit) {
    val colors = PocketTheme.colors
    Box(
        modifier = Modifier
            .semantics {
                contentDescription = VIEWPORT_LOCK
                stateDescription = if (locked) "locked" else "unlocked"
            }
            .clip(RoundedCornerShape(4.dp))
            .background(colors.Panel)
            .border(
                1.dp,
                if (locked) colors.PhosphorDim else colors.Amber,
                RoundedCornerShape(4.dp)
            )
            .phosphorClickable(onClick = onClick)
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val iconColor = if (locked) colors.Phosphor else colors.Amber
            val strokeWidth = 2.dp.toPx()
            drawRoundRect(
                color = iconColor,
                topLeft = Offset(3.dp.toPx(), 8.dp.toPx()),
                size = Size(12.dp.toPx(), 9.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = Stroke(width = strokeWidth)
            )
            if (locked) {
                drawArc(
                    color = iconColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(5.dp.toPx(), 2.dp.toPx()),
                    size = Size(8.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawLine(
                    color = iconColor,
                    start = Offset(5.dp.toPx(), 7.dp.toPx()),
                    end = Offset(5.dp.toPx(), 10.dp.toPx()),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = iconColor,
                    start = Offset(13.dp.toPx(), 7.dp.toPx()),
                    end = Offset(13.dp.toPx(), 10.dp.toPx()),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            } else {
                drawArc(
                    color = iconColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(8.dp.toPx(), 2.dp.toPx()),
                    size = Size(8.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawLine(
                    color = iconColor,
                    start = Offset(16.dp.toPx(), 7.dp.toPx()),
                    end = Offset(16.dp.toPx(), 10.dp.toPx()),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
