package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp

/**
 * How wide the widest of [texts] is on one line in [style]: room for a
 * column or a control that keeps one width whichever of them it shows.
 */
@Composable
fun widestOf(texts: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, density) {
        with(density) { (texts.maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width } ?: 0).toDp() }
    }
}

/** [widestOf] for one text. */
@Composable
fun widthOf(text: String, style: TextStyle): Dp = widestOf(listOf(text), style)
