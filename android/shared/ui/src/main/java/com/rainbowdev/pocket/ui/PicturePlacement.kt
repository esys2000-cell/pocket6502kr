package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.FrameScale
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.PictureShape

/** A rectangle on the surface, in pixels. Plain numbers, so it's tested without a device. */
internal data class Placement(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * Where a frame of [frameWidth] × [frameHeight] goes on a [surfaceWidth] ×
 * [surfaceHeight] surface: the picture area is the largest of [shape]'s
 * shape centred on the surface, and the frame the largest of its own shape
 * (its pixels [PictureShape.pixelAspect] wide) centred in that. A machine's
 * frames are its picture's shape, and fill the area; a core that crops each
 * screen to what the game shows (the Amiga, BORDER off) sends frames of
 * other shapes, which fit inside the area without it changing size.
 */
internal fun picturePlacement(shape: PictureShape, frameWidth: Int, frameHeight: Int, surfaceWidth: Float, surfaceHeight: Float): Placement {
    val area = fitCentred(shape.aspect, Placement(0f, 0f, surfaceWidth, surfaceHeight))
    if (frameWidth <= 0 || frameHeight <= 0) return area
    return fitCentred(frameWidth * shape.pixelAspect / frameHeight, area)
}

/**
 * Frame pixels per screen pixel, across and down, of a [frame] drawn by
 * [picturePlacement] on a [surfaceWidth] × [surfaceHeight] surface: how far
 * a finger on the picture moves the mouse. A cropped frame (the Amiga,
 * BORDER off) is drawn bigger, so each of its pixels takes more of the
 * finger's way, as it does on the screen.
 */
internal fun pictureScale(shape: PictureShape, frame: FrameSize, surfaceWidth: Float, surfaceHeight: Float): FrameScale {
    val drawn = picturePlacement(shape, frame.width, frame.height, surfaceWidth, surfaceHeight)
    return FrameScale(x = frame.width / drawn.width, y = frame.height / drawn.height)
}

/** The largest rectangle of [aspect] (width over height) centred in [within]. */
private fun fitCentred(aspect: Float, within: Placement): Placement {
    val width = minOf(within.width, within.height * aspect)
    val height = width / aspect
    return Placement(within.left + (within.width - width) / 2, within.top + (within.height - height) / 2, width, height)
}
