package com.pocket6502.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocket6502.core.Pocket6502Constants

/**
 * Where the game screen's parts go, in dp, for a screen of [screenWidth] ×
 * [screenHeight]: the picture, the toolbar under it and the strips each side.
 * Plain numbers, so it's tested without a device.
 *
 * [viewportScale] is the user's picture size (FIT = 1). In Full keyboard mode
 * the picture is the largest that fits above the toolbar (the size setting
 * doesn't apply), it sits at the bottom with the keyboard over it, and there
 * are no side strips.
 */
class GameLayout(
    screenWidth: Float,
    screenHeight: Float,
    toolbarHeight: Float,
    viewportScale: Float,
    val fullKeyboard: Boolean
) {
    private val aspect = Pocket6502Constants.VIEWPORT_WIDTH.toFloat() / Pocket6502Constants.VIEWPORT_HEIGHT

    /** The largest picture that fits beside nothing and above the toolbar. */
    private val maxGameHeight = minOf(screenHeight - toolbarHeight, screenWidth / aspect)

    /** The picture at the user's size; it decides the strips' width even in Full mode. */
    private val scaledGameHeight = maxGameHeight * viewportScale

    /** The picture as drawn. */
    val gameHeightDp: Float = if (fullKeyboard) maxGameHeight else scaledGameHeight
    val gameWidthDp: Float = gameHeightDp * aspect

    /** Each side strip (keyboard or custom controls); none in Full mode. */
    val stripWidthDp: Float =
        if (fullKeyboard) 0f else ((screenWidth - scaledGameHeight * aspect) / 2).coerceAtLeast(0f)

    /** The middle column: picture and toolbar. */
    val centerWidthDp: Float = if (fullKeyboard) screenWidth else scaledGameHeight * aspect

    /** Above and below the picture and toolbar, centring them; 0 in Full mode (they sit at the bottom). */
    val verticalPaddingDp: Float =
        if (fullKeyboard) 0f else (screenHeight - gameHeightDp - toolbarHeight) / 2

    val gameHeight: Dp get() = gameHeightDp.dp
    val gameWidth: Dp get() = gameWidthDp.dp
    val stripWidth: Dp get() = stripWidthDp.dp
    val centerWidth: Dp get() = centerWidthDp.dp
    val verticalPadding: Dp get() = verticalPaddingDp.dp
}
