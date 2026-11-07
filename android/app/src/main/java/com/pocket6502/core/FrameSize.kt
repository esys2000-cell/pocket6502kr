package com.pocket6502.core

/**
 * The size of the frames an engine draws, in pixels: the picture's shape
 * on screen ([com.pocket6502.ui.GameLayout]) and the save pictures'.
 */
data class FrameSize(val width: Int, val height: Int) {
    /** Width over height. */
    val aspect: Float get() = width.toFloat() / height

    /** Frame pixels per screen pixel with the frame drawn fit-centred in [widthPx] × [heightPx]. */
    fun scaleIn(widthPx: Float, heightPx: Float): Float = maxOf(width / widthPx, height / heightPx)

    companion object {
        /** AppleWin's frame: the Apple II's 560 × 384 screen. */
        val APPLE_II = FrameSize(Pocket6502Constants.VIEWPORT_WIDTH, Pocket6502Constants.VIEWPORT_HEIGHT)
    }
}
