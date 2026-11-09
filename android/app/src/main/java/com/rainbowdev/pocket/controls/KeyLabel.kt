package com.rainbowdev.pocket.controls

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme

/** How a key label ended up being drawn. */
enum class KeyLabelFit {
    /** Fits at the normal size. */
    NORMAL,
    /** Only fits at the small size. */
    SMALL,
    /** Doesn't fit even at the small size; cut off with "…". */
    TRUNCATED
}

object KeyLabelSizes {
    val Normal: TextUnit = 11.sp
    val Small: TextUnit = 8.sp
}

private val LabelHorizontalPadding = 4.dp
private val LabelVerticalPadding = 2.dp

private data class FittedLabel(
    val lines: List<String>,
    val fontSize: TextUnit,
    val fit: KeyLabelFit
)

/**
 * Draws a key label using only two text sizes (normal and small), so a strip of
 * keys always looks orderly. Labels that don't fit even at the small size are
 * cut off with "…".
 *
 * Used by the in-game strip, the editor strip and the label dialog preview, so
 * all three look the same.
 */
@Composable
fun KeyLabel(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    onFit: ((KeyLabelFit) -> Unit)? = null
) {
    val measurer = rememberTextMeasurer()
    val font = PocketTheme.fontFamily
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = LabelHorizontalPadding, vertical = LabelVerticalPadding),
        contentAlignment = Alignment.Center
    ) {
        val maxWidthPx = constraints.maxWidth
        val maxHeightPx = constraints.maxHeight
        val fitted = remember(text, maxWidthPx, maxHeightPx, measurer, font) {
            fitLabel(measurer, KeyLabelRules.lines(text), font, maxWidthPx, maxHeightPx)
        }
        if (onFit != null) {
            LaunchedEffect(fitted.fit) { onFit(fitted.fit) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            fitted.lines.forEach { line ->
                Text(
                    text = line,
                    style = labelStyle(fitted.fontSize, font),
                    color = color,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

private fun labelStyle(size: TextUnit, font: FontFamily) = TextStyle(
    fontFamily = font,
    fontWeight = FontWeight.Bold,
    fontSize = size,
    lineHeight = size * 1.1f,
    textAlign = TextAlign.Center
)

private fun fitLabel(
    measurer: TextMeasurer,
    lines: List<String>,
    font: FontFamily,
    maxWidthPx: Int,
    maxHeightPx: Int
): FittedLabel {
    if (lines.isEmpty()) return FittedLabel(emptyList(), KeyLabelSizes.Normal, KeyLabelFit.NORMAL)
    if (fits(measurer, lines, labelStyle(KeyLabelSizes.Normal, font), maxWidthPx, maxHeightPx)) {
        return FittedLabel(lines, KeyLabelSizes.Normal, KeyLabelFit.NORMAL)
    }
    val style = labelStyle(KeyLabelSizes.Small, font)
    if (fits(measurer, lines, style, maxWidthPx, maxHeightPx)) {
        return FittedLabel(lines, KeyLabelSizes.Small, KeyLabelFit.SMALL)
    }
    val truncated = lines.map { line -> ellipsize(measurer, line, style, maxWidthPx) }
    return FittedLabel(truncated, KeyLabelSizes.Small, KeyLabelFit.TRUNCATED)
}

private fun fits(
    measurer: TextMeasurer,
    lines: List<String>,
    style: TextStyle,
    maxWidthPx: Int,
    maxHeightPx: Int
): Boolean {
    var totalHeight = 0
    for (line in lines) {
        val result = measure(measurer, line, style)
        if (result.first > maxWidthPx) return false
        totalHeight += result.second
    }
    return totalHeight <= maxHeightPx
}

private fun ellipsize(
    measurer: TextMeasurer,
    line: String,
    style: TextStyle,
    maxWidthPx: Int
): String {
    if (measure(measurer, line, style).first <= maxWidthPx) return line
    var end = line.length
    while (end > 0) {
        end = line.offsetByCodePoints(end, -1)
        val candidate = line.substring(0, end).trimEnd() + "…"
        if (measure(measurer, candidate, style).first <= maxWidthPx) return candidate
    }
    return "…"
}

/** Returns (width, height) in px of [text] drawn on a single unconstrained line. */
private fun measure(measurer: TextMeasurer, text: String, style: TextStyle): Pair<Int, Int> {
    val result = measurer.measure(
        text = text,
        style = style,
        softWrap = false,
        maxLines = 1,
        constraints = Constraints()
    )
    return result.size.width to result.size.height
}
