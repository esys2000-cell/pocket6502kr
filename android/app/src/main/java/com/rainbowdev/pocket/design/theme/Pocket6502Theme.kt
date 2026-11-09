package com.rainbowdev.pocket.design.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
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
import com.pocket6502.R

/**
 * The colours an app's screens are drawn in, given by its theme
 * ([PocketTheme.colors]; SHARED_MODULES_DESIGN.md 4.12). The names are
 * still the phosphor look's; they become what each colour is for in a
 * later step.
 */
class PocketColors(
    val Background: Color,
    val Panel: Color,
    val PanelRaised: Color,
    val Phosphor: Color,
    val PhosphorBright: Color,
    val PhosphorDim: Color,
    val PhosphorMuted: Color,
    val ActiveFill: Color,
    val Amber: Color,
    /** Behind a write-protected drive's light on the pill: cool, unlike any phosphor green or the amber badges. */
    val Silver: Color,
    val Error: Color,
    val Divider: Color,

    val DarkPanel: Color,
    val DarkPanelDeep: Color,
    val DarkSurface: Color,
    val Border: Color,
    val BorderMuted: Color,
    val Overlay: Color,
    val Warning: Color,
    val ErrorDark: Color,
    val ErrorPanel: Color,
    val ErrorPanelBg: Color,
    val Success: Color,
    val SuccessDim: Color,
    val InvalidText: Color,
    val InvalidBg: Color,

    val DiskWoz: Color,
    val DiskHdv: Color,
    val Disk2mg: Color,
    val DiskNib: Color,
    val DiskZip: Color,
    val DiskOther: Color,

    val EditorBg: Color,
    val EditorSurface: Color,
    val EditorBorder: Color,

    val ButtonHover: Color,
    val ButtonActive: Color,
    val ButtonLabel: Color,
    val ButtonLabelDim: Color,

    val RomWarning: Color,
    val RomError: Color,
    val RomErrorDark: Color,
    val RomErrorDeep: Color,

    // Disk browser game cards (disk/library).
    /** The strip under a card's picture that holds its badges. */
    val CardBadgeStrip: Color,
    val FolderCardBg: Color,
    /** Games of a model group with a badge (the IIgs's): the badge and top edge of their cards. */
    val GroupBadge: Color,

    // Asimov download browser.
    val AsimovCountText: Color,
    val AsimovProgress: Color,
    val AsimovRowFailed: Color,
    val AsimovRowQueued: Color,
    val AsimovIconFailed: Color,
    val AsimovIconDoneBg: Color,
    val AsimovIconFailedBg: Color,
    val AsimovIconQueuedBg: Color,
    val AsimovIconIdleBg: Color,

    /**
     * Generated covers: background and text colour pairs. A game always gets
     * the same pair, picked from its title.
     */
    val CoverPalette: List<Pair<Color, Color>>
)

/** Pocket6502's colours: a green phosphor screen. */
val Pocket6502Palette = PocketColors(
    Background = Color(0xFF030704),
    Panel = Color(0xF2070E08),
    PanelRaised = Color(0xFF0B160D),
    Phosphor = Color(0xFF4DFF5B),
    PhosphorBright = Color(0xFFE3FFE5),
    PhosphorDim = Color(0xFF197A2A),
    PhosphorMuted = Color(0xFF4E8A56),
    ActiveFill = Color(0x4D33FF4A),
    Amber = Color(0xFFFFC857),
    Silver = Color(0xFFC9D3DD),
    Error = Color(0xFFFF6262),
    Divider = Color(0xFF12391A),
    DarkPanel = Color(0xFF0A2A0A),
    DarkPanelDeep = Color(0xFF0A1A0A),
    DarkSurface = Color(0xFF0A0A0A),
    Border = Color(0xFF2A4A2A),
    BorderMuted = Color(0xFF2A2A2A),
    Overlay = Color(0xCC000000),
    Warning = Color(0xFFFFCC55),
    ErrorDark = Color(0xFFAA4444),
    ErrorPanel = Color(0xFF774444),
    ErrorPanelBg = Color(0xFF2A1A1A),
    Success = Color(0xFF66FF88),
    SuccessDim = Color(0xFF33BB66),
    InvalidText = Color(0xFFFF7777),
    InvalidBg = Color(0xFF301515),
    DiskWoz = Color(0xFFAA55CC),
    DiskHdv = Color(0xFF33AAAA),
    Disk2mg = Color(0xFF55AA55),
    DiskNib = Color(0xFFAA7733),
    DiskZip = Color(0xFF6688BB),
    DiskOther = Color(0xFFAA8833),
    EditorBg = Color(0xFF040C06),
    EditorSurface = Color(0xFF161616),
    EditorBorder = Color(0xFF1A3A1A),
    ButtonHover = Color(0xFF3F5549),
    ButtonActive = Color(0xFF496358),
    ButtonLabel = Color(0xFF191812),
    ButtonLabelDim = Color(0xFF4D483B),
    RomWarning = Color(0xFFDCB450),
    RomError = Color(0xFFCC5555),
    RomErrorDark = Color(0xFFAA5555),
    RomErrorDeep = Color(0xFF883333),
    CardBadgeStrip = Color(0xFF050A06),
    FolderCardBg = Color(0xFF151B10),
    GroupBadge = Color(0xFFC78BFF),
    AsimovCountText = Color(0xFF88AA88),
    AsimovProgress = Color(0xFF2E7D4F),
    AsimovRowFailed = Color(0xFF2A1616),
    AsimovRowQueued = Color(0xFF161E2A),
    AsimovIconFailed = Color(0xFFAA3333),
    AsimovIconDoneBg = Color(0xFF0A1A0A),
    AsimovIconFailedBg = Color(0xFF1A0A0A),
    AsimovIconQueuedBg = Color(0xFF0A1020),
    AsimovIconIdleBg = Color(0xFF0A1A2A),
    CoverPalette = listOf(
            Color(0xFF13233F) to Color(0xFF9CC4FF), // blue
            Color(0xFF3A1C12) to Color(0xFFFFB38A), // rust
            Color(0xFF2A1236) to Color(0xFFE2A8FF), // purple
            Color(0xFF12301C) to Color(0xFF8CFFA8), // green
            Color(0xFF33300F) to Color(0xFFFFE58A), // gold
            Color(0xFF0F2E33) to Color(0xFF8AF2FF), // teal
            Color(0xFF361221) to Color(0xFFFF9CC0), // pink
            Color(0xFF26261E) to Color(0xFFE8E2C8)  // stone
        )
)

private val LocalPocketColors = staticCompositionLocalOf<PocketColors> {
    error("No colours: draw inside the app's theme")
}

private val LocalPocketFontFamily = staticCompositionLocalOf<FontFamily> {
    error("No font: draw inside the app's theme")
}

/** What the app's theme gives the composables inside it. */
object PocketTheme {
    val colors: PocketColors
        @Composable @ReadOnlyComposable get() = LocalPocketColors.current

    /** The one font the app's text is in. */
    val fontFamily: FontFamily
        @Composable @ReadOnlyComposable get() = LocalPocketFontFamily.current
}

/** Pocket6502's font: Phosphor II, the Apple II's characters. */
private val Pocket6502FontFamily: FontFamily = FontFamily(Font(R.font.phosphor_ii))

private fun colorSchemeOf(colors: PocketColors) = darkColorScheme(
    primary = colors.Phosphor,
    onPrimary = colors.Background,
    secondary = colors.PhosphorMuted,
    background = colors.Background,
    onBackground = colors.PhosphorBright,
    surface = colors.Panel,
    onSurface = colors.PhosphorBright,
    surfaceVariant = colors.PanelRaised,
    onSurfaceVariant = colors.PhosphorMuted,
    error = colors.Error
)

private fun typographyIn(font: FontFamily) = Typography(
    bodyLarge = TextStyle(fontFamily = font),
    bodyMedium = TextStyle(fontFamily = font),
    bodySmall = TextStyle(fontFamily = font),
    labelLarge = TextStyle(fontFamily = font),
    labelMedium = TextStyle(fontFamily = font),
    labelSmall = TextStyle(fontFamily = font),
    titleLarge = TextStyle(fontFamily = font),
    titleMedium = TextStyle(fontFamily = font),
    titleSmall = TextStyle(fontFamily = font)
)

@Composable
fun Pocket6502Theme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPocketColors provides Pocket6502Palette,
        LocalPocketFontFamily provides Pocket6502FontFamily
    ) {
        MaterialTheme(
            colorScheme = colorSchemeOf(Pocket6502Palette),
            typography = typographyIn(Pocket6502FontFamily),
            content = content
        )
    }
}

fun Modifier.phosphorClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val colors = PocketTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    drawWithContent {
        drawContent()
        if (pressed) {
            val corner = CornerRadius(6.dp.toPx())
            drawRoundRect(
                color = colors.ActiveFill,
                cornerRadius = corner
            )
            drawRoundRect(
                color = colors.Phosphor.copy(alpha = 0.18f),
                cornerRadius = corner,
                style = Stroke(7.dp.toPx())
            )
            drawRoundRect(
                color = colors.Phosphor,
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
