package com.pocket6502.ui.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.R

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

    val DarkPanel = Color(0xFF0A2A0A)
    val DarkPanelDeep = Color(0xFF0A1A0A)
    val DarkSurface = Color(0xFF0A0A0A)
    val Border = Color(0xFF2A4A2A)
    val BorderMuted = Color(0xFF2A2A2A)
    val Overlay = Color(0xCC000000)
    val Warning = Color(0xFFFFCC55)
    val ErrorBright = Color(0xFFFF5252)
    val ErrorDark = Color(0xFFAA4444)
    val ErrorPanel = Color(0xFF774444)
    val ErrorPanelBg = Color(0xFF2A1A1A)
    val Success = Color(0xFF66FF88)
    val SuccessDim = Color(0xFF33BB66)
    val InvalidRed = Color(0xFF7A2929)
    val InvalidText = Color(0xFFFF7777)
    val InvalidBg = Color(0xFF301515)

    val DiskDsk = Phosphor
    val DiskWoz = Color(0xFFAA55CC)
    val DiskHdv = Color(0xFF33AAAA)
    val Disk2mg = Color(0xFF55AA55)
    val DiskNib = Color(0xFFAA7733)
    val DiskZip = Color(0xFF6688BB)
    val DiskOther = Color(0xFFAA8833)

    val EditorBg = Color(0xFF040C06)
    val EditorSurface = Color(0xFF161616)
    val EditorGrid = Color(0xFF193319)
    val EditorGridDark = Color(0xFF202020)
    val EditorBorder = Color(0xFF1A3A1A)

    val ButtonIdle = Color(0xFF52625A)
    val ButtonHover = Color(0xFF3F5549)
    val ButtonActive = Color(0xFF496358)
    val ButtonDisabled = Color(0xFF58635D)
    val ButtonLabel = Color(0xFF191812)
    val ButtonLabelDim = Color(0xFF4D483B)

    val RomWarning = Color(0xFFDCB450)
    val RomError = Color(0xFFCC5555)
    val RomErrorDark = Color(0xFFAA5555)
    val RomErrorDeep = Color(0xFF883333)

    val DiskActivity = Color(0x264CAF50)

    // Disk browser game cards (disk/library).
    /** The strip under a card's picture that holds its badges. */
    val CardBadgeStrip = Color(0xFF050A06)
    val FolderCardBg = Color(0xFF151B10)
    /** Apple IIgs games: greyed, since this emulator can't run them. */
    val IIgsBadge = Color(0xFFBBBBBB)
    val IIgsCoverBg = Color(0xFF1C1C1C)
    val IIgsCoverText = Color(0xFF8A8A8A)

    // Asimov download browser.
    val AsimovSearchBg = Color(0xFF040C06)
    val AsimovFilterBg = Color(0xFF0A2812)
    val AsimovClearText = Color(0xFFDCB450)
    val AsimovClearBg = Color(0xFF1E1408)
    val AsimovClearBorder = Color(0xFF64501E)
    val AsimovCountText = Color(0xFF88AA88)
    val AsimovFindBg = Color(0xFF0A1A2A)
    val AsimovProgress = Color(0xFF2E7D4F)
    val AsimovRowFailed = Color(0xFF2A1616)
    val AsimovRowQueued = Color(0xFF161E2A)
    val AsimovIconFailed = Color(0xFFAA3333)
    val AsimovIconDoneBg = Color(0xFF0A1A0A)
    val AsimovIconFailedBg = Color(0xFF1A0A0A)
    val AsimovIconQueuedBg = Color(0xFF0A1020)
    val AsimovIconIdleBg = Color(0xFF0A1A2A)

    /**
     * Generated covers: background and text colour pairs. A game always gets
     * the same pair, picked from its title.
     */
    val CoverPalette = listOf(
        Color(0xFF13233F) to Color(0xFF9CC4FF), // blue
        Color(0xFF3A1C12) to Color(0xFFFFB38A), // rust
        Color(0xFF2A1236) to Color(0xFFE2A8FF), // purple
        Color(0xFF12301C) to Color(0xFF8CFFA8), // green
        Color(0xFF33300F) to Color(0xFFFFE58A), // gold
        Color(0xFF0F2E33) to Color(0xFF8AF2FF), // teal
        Color(0xFF361221) to Color(0xFFFF9CC0), // pink
        Color(0xFF26261E) to Color(0xFFE8E2C8)  // stone
    )
}

object Pocket6502Shapes {
    val Small = RoundedCornerShape(4.dp)
    val Medium = RoundedCornerShape(6.dp)
    val Large = RoundedCornerShape(8.dp)
    val XSmall = RoundedCornerShape(3.dp)
    val XLarge = RoundedCornerShape(12.dp)
}

object Pocket6502Type {
    val Tiny = 9.sp
    val Small = 10.sp
    val Body = 11.sp
    val Label = 12.sp
    val Title = 13.sp
    val Subtitle = 14.sp
    val Header = 18.sp
}

object Pocket6502Spacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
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
