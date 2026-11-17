package com.rainbowdev.pocket.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Where the game screen's parts go, in dp, for a screen of [screenWidth] ×
 * [screenHeight]: the picture, the toolbar under it and the strips each side.
 * Plain numbers, so it's tested without a device.
 *
 * [viewportScale] is the user's picture size (FIT = 1). While the Full
 * keyboard's keys are showing ([keyboardOverPicture]) the picture is the
 * largest that fits above the toolbar (the size setting doesn't apply), it
 * sits at the bottom with the keys over it, and there are no side strips.
 * Full with its keys hidden is laid out like any other mode.
 */
class GameLayout(
    screenWidth: Float,
    screenHeight: Float,
    toolbarHeight: Float,
    viewportScale: Float,
    val keyboardOverPicture: Boolean,
    /** The picture's width over its height, as the machine's screen shows it ([com.rainbowdev.pocket.core.PictureShape]). */
    private val aspect: Float
) {

    /** The largest picture that fits beside nothing and above the toolbar. */
    private val maxGameHeight = minOf(screenHeight - toolbarHeight, screenWidth / aspect)

    /** The picture at the user's size; it decides the strips' width even under the keys. */
    private val scaledGameHeight = maxGameHeight * viewportScale

    /** The picture as drawn. */
    val gameHeightDp: Float = if (keyboardOverPicture) maxGameHeight else scaledGameHeight
    val gameWidthDp: Float = gameHeightDp * aspect

    /** Each side strip (keyboard or custom controls); none under the keys. */
    val stripWidthDp: Float =
        if (keyboardOverPicture) 0f else ((screenWidth - scaledGameHeight * aspect) / 2).coerceAtLeast(0f)

    /** The middle column: picture and toolbar. */
    val centerWidthDp: Float = if (keyboardOverPicture) screenWidth else scaledGameHeight * aspect

    /** Above and below the picture and toolbar, centring them; 0 under the keys (they sit at the bottom). */
    val verticalPaddingDp: Float =
        if (keyboardOverPicture) 0f else (screenHeight - gameHeightDp - toolbarHeight) / 2

    val gameHeight: Dp get() = gameHeightDp.dp
    val gameWidth: Dp get() = gameWidthDp.dp
    val stripWidth: Dp get() = stripWidthDp.dp
    val centerWidth: Dp get() = centerWidthDp.dp
    val verticalPadding: Dp get() = verticalPaddingDp.dp
}
