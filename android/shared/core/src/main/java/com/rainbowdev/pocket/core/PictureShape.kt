package com.rainbowdev.pocket.core

/** How an engine's frames draw each of the machine's lines. */
enum class FrameLines {
    /** As they are: one row a line, or a line on rows alike. */
    PLAIN,
    /**
     * Each line a row of picture, then a dark row: an emulator's own
     * scanline look. A magnified picture reads each line from its picture
     * row, so the dark rows don't cut through the letters.
     */
    PICTURE_THEN_GAP
}

/**
 * A machine's picture as its own screen shows it: its frames' pixels
 * ([frame]), each [pixelAspect] as wide as it is tall, drawing its
 * lines as [lines] says.
 */
data class PictureShape(val frame: FrameSize, val pixelAspect: Float, val lines: FrameLines = FrameLines.PLAIN) {
    /** The picture's width over its height. */
    val aspect: Float get() = frame.width * pixelAspect / frame.height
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
