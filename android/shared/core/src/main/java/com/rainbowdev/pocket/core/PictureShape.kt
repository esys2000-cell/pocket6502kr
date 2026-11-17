package com.rainbowdev.pocket.core

/**
 * A machine's picture as its own screen shows it: its frames' pixels
 * ([frame]), each [pixelAspect] as wide as it is tall.
 */
data class PictureShape(val frame: FrameSize, val pixelAspect: Float) {
    /** The picture's width over its height. */
    val aspect: Float get() = frame.width * pixelAspect / frame.height

    /** Frame pixels per screen pixel, across and down, with the picture drawn in its shape fit-centred in [widthPx] × [heightPx]. */
    fun scaleIn(widthPx: Float, heightPx: Float): FrameScale {
        val drawnWidth = minOf(widthPx, heightPx * aspect)
        return FrameScale(x = frame.width / drawnWidth, y = frame.height / (drawnWidth / aspect))
    }
}

/** Frame pixels per screen pixel, across ([x]) and down ([y]). */
data class FrameScale(val x: Float, val y: Float)

/**
 * A frame grabbed from the screen, as [width] × [height] ARGB pixels
 * ([frame]: width, height, then the pixels row by row), each [pixelAspect]
 * as wide as it is tall.
 */
class ScreenGrab(val frame: IntArray, val pixelAspect: Float) {
    val width: Int get() = frame[0]
    val height: Int get() = frame[1]
}
