package com.rainbowdev.pocket.design.hints

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme

/** The colour a hint is drawn in: amber for a warning, else phosphor green. */
@Composable
@ReadOnlyComposable
internal fun HintSpec.accent(): Color = if (warning) PocketTheme.colors.Amber else PocketTheme.colors.Phosphor

/** A hint's bubble: title, text, and how to turn hints off. */
@Composable
internal fun HintBubble(spec: HintSpec, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .widthIn(max = BUBBLE_MAX_WIDTH)
            .background(PocketTheme.colors.PanelRaised, shape)
            .border(1.5.dp, spec.accent(), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            spec.title,
            color = spec.accent(),
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            spec.text,
            color = PocketTheme.colors.PhosphorBright,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Tap anywhere to close · HELP → HINTS turns hints off",
            color = PocketTheme.colors.PhosphorMuted,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 10.sp
        )
    }
}

internal val BUBBLE_MAX_WIDTH = 260.dp

/** The narrowest a bubble gets to fit beside its target ([HintPlacements.widthBeside]). */
internal val BUBBLE_MIN_WIDTH = 200.dp
