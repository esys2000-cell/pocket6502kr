package com.rainbowdev.pocket.design.theme

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/**
 * The colours an app's screens are drawn in: each app's own, which its
 * activity gives [PocketTheme] ([PocketTheme.colors];
 * SHARED_MODULES_DESIGN.md 4.12). The names are still the phosphor look's;
 * they become what each colour is for in a later step.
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
    /** The machine tab in the corner of a game card's picture. */
    val MachineTab: Color,

    // The online libraries' browser.
    val OnlineCountText: Color,
    val OnlineProgress: Color,
    val OnlineRowFailed: Color,
    val OnlineRowQueued: Color,
    val OnlineIconFailed: Color,
    val OnlineIconDoneBg: Color,
    val OnlineIconFailedBg: Color,
    val OnlineIconQueuedBg: Color,
    val OnlineIconIdleBg: Color,

    /**
     * Generated covers: background and text colour pairs. A game always gets
     * the same pair, picked from its title.
     */
    val CoverPalette: List<Pair<Color, Color>>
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

/** Draws [content] in an app's look: its [colors] and its one [font], for the shared screens and Material's. */
@Composable
fun PocketTheme(colors: PocketColors, font: FontFamily, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPocketColors provides colors,
        LocalPocketFontFamily provides font
    ) {
        MaterialTheme(
            colorScheme = colorSchemeOf(colors),
            typography = typographyIn(font),
            content = content
        )
    }
}

/**
 * Whether [focusFrame]s are drawn: only while the app has the controller
 * (a menu, a screen over the game, nothing running). While the game has
 * it, a button that keeps the focus behind the scenes shows nothing: the
 * d-pad drives the game, not the app.
 */
val LocalFocusFramesShown = compositionLocalOf { true }

/**
 * The app's one focus look: a bright frame while [interactionSource] says
 * this is focused (a controller's d-pad or a keyboard's arrows have moved
 * to it). Everything that can take focus draws it, so focus is never lost
 * from sight.
 */
fun Modifier.focusFrame(interactionSource: InteractionSource): Modifier = composed {
    val colors = PocketTheme.colors
    val focused by interactionSource.collectIsFocusedAsState()
    val shown = LocalFocusFramesShown.current
    drawWithContent {
        drawContent()
        if (focused && shown) {
            val corner = CornerRadius(6.dp.toPx())
            drawRoundRect(color = colors.PhosphorBright.copy(alpha = 0.25f), cornerRadius = corner, style = Stroke(8.dp.toPx()))
            drawRoundRect(color = colors.PhosphorBright, cornerRadius = corner, style = Stroke(3.dp.toPx()))
        }
    }
}

/**
 * Tappable, drawn lit while pressed, and framed while focused ([focusFrame]).
 * [onLongClick], when given, is a long press too, which screen readers
 * offer as [onLongClickLabel].
 */
fun Modifier.phosphorClickable(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = composed {
    val colors = PocketTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    focusFrame(interactionSource).drawWithContent {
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
    }.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onLongClickLabel = onLongClickLabel,
        onLongClick = onLongClick,
        onClick = onClick
    )
}
