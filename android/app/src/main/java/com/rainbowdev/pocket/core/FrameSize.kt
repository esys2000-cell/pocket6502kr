package com.rainbowdev.pocket.core

/**
 * The size of the frames an engine draws, in pixels: the picture's shape
 * on screen ([com.rainbowdev.pocket.ui.GameLayout]) and the save pictures'.
 */
data class FrameSize(val width: Int, val height: Int) {
    /** Width over height. */
    val aspect: Float get() = width.toFloat() / height

    /** Frame pixels per screen pixel with the frame drawn fit-centred in [widthPx] × [heightPx]. */
    fun scaleIn(widthPx: Float, heightPx: Float): Float = maxOf(width / widthPx, height / heightPx)
}
