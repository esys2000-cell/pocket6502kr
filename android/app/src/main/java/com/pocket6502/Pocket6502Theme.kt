package com.pocket6502

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

object Pocket6502Colors {
    val Background = Color(0xFF030704)
    val Panel = Color(0xF2070E08)
    val PanelRaised = Color(0xFF0B160D)
    val Phosphor = Color(0xFF4DFF5B)
    val PhosphorBright = Color(0xFFE3FFE5)
    val PhosphorDim = Color(0xFF197A2A)
    val PhosphorMuted = Color(0xFF4E8A56)
    val ActiveFill = Color(0x4D33FF4A)
    val Amber = Color(0xFFFFC857)
    val Error = Color(0xFFFF6262)
    val Divider = Color(0xFF12391A)
}

val Pocket6502FontFamily: FontFamily = FontFamily(Font(R.font.phosphor_ii))

private val Pocket6502ColorScheme = darkColorScheme(
    primary = Pocket6502Colors.Phosphor,
    onPrimary = Pocket6502Colors.Background,
    secondary = Pocket6502Colors.PhosphorMuted,
    background = Pocket6502Colors.Background,
    onBackground = Pocket6502Colors.PhosphorBright,
    surface = Pocket6502Colors.Panel,
    onSurface = Pocket6502Colors.PhosphorBright,
    surfaceVariant = Pocket6502Colors.PanelRaised,
    onSurfaceVariant = Pocket6502Colors.PhosphorMuted,
    error = Pocket6502Colors.Error
)

private val Pocket6502Typography = Typography(
    bodyLarge = TextStyle(fontFamily = Pocket6502FontFamily),
    bodyMedium = TextStyle(fontFamily = Pocket6502FontFamily),
    bodySmall = TextStyle(fontFamily = Pocket6502FontFamily),
    labelLarge = TextStyle(fontFamily = Pocket6502FontFamily),
    labelMedium = TextStyle(fontFamily = Pocket6502FontFamily),
    labelSmall = TextStyle(fontFamily = Pocket6502FontFamily),
    titleLarge = TextStyle(fontFamily = Pocket6502FontFamily),
    titleMedium = TextStyle(fontFamily = Pocket6502FontFamily),
    titleSmall = TextStyle(fontFamily = Pocket6502FontFamily)
)

@Composable
fun Pocket6502Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Pocket6502ColorScheme,
        typography = Pocket6502Typography,
        content = content
    )
}

fun Modifier.phosphorClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    drawWithContent {
        drawContent()
        if (pressed) {
            val corner = CornerRadius(6.dp.toPx())
            drawRoundRect(
                color = Pocket6502Colors.ActiveFill,
                cornerRadius = corner
            )
            drawRoundRect(
                color = Pocket6502Colors.Phosphor.copy(alpha = 0.18f),
                cornerRadius = corner,
                style = Stroke(7.dp.toPx())
            )
            drawRoundRect(
                color = Pocket6502Colors.Phosphor,
                cornerRadius = corner,
                style = Stroke(2.dp.toPx())
            )
        }
    }.clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onClick = onClick
    )
}
