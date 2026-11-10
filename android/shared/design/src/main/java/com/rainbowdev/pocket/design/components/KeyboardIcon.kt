package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/**
 * A small keyboard: an outline with two rows of keys and a space bar, at
 * [width] (height is about 60% of it). Drawn, not a font glyph: the Apple
 * font has no ⌨, and the system's doesn't match the toolbar.
 */
@Composable
fun KeyboardIcon(color: Color, width: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width, width * 0.6f)) { drawKeyboard(color) }
}

private fun DrawScope.drawKeyboard(color: Color) {
    val w = size.width
    val h = size.height
    val line = w * 0.07f
    // The outline, inset by half its stroke so it isn't clipped.
    drawRoundRect(
        color = color,
        topLeft = Offset(line / 2, line / 2),
        size = Size(w - line, h - line),
        cornerRadius = CornerRadius(w * 0.1f),
        style = Stroke(width = line)
    )
    // Keys inside the outline: two rows of 5, then a space bar.
    val inset = line * 2.2f
    val innerW = w - inset * 2
    val innerH = h - inset * 2
    val rows = 3
    val gap = innerH * 0.14f
    val keyH = (innerH - gap * (rows - 1)) / rows
    val cols = 5
    val colGap = innerW * 0.07f
    val keyW = (innerW - colGap * (cols - 1)) / cols
    for (row in 0 until 2) {
        val y = inset + row * (keyH + gap)
        for (col in 0 until cols) {
            drawRect(color, Offset(inset + col * (keyW + colGap), y), Size(keyW, keyH))
        }
    }
    // The space bar: the middle three key widths.
    val spaceX = inset + keyW + colGap
    drawRect(color, Offset(spaceX, inset + 2 * (keyH + gap)), Size(keyW * 3 + colGap * 2, keyH))
}
