package com.rainbowdev.pocket.ui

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
internal fun picturePlacement(shape: PictureShape, frameWidth: Int, frameHeight: Int, surfaceWidth: Int, surfaceHeight: Int): Placement {
    val area = fitCentred(shape.aspect, Placement(0f, 0f, surfaceWidth.toFloat(), surfaceHeight.toFloat()))
    if (frameWidth <= 0 || frameHeight <= 0) return area
    return fitCentred(frameWidth * shape.pixelAspect / frameHeight, area)
}

/** The largest rectangle of [aspect] (width over height) centred in [within]. */
private fun fitCentred(aspect: Float, within: Placement): Placement {
    val width = minOf(within.width, within.height * aspect)
    val height = width / aspect
    return Placement(within.left + (within.width - width) / 2, within.top + (within.height - height) / 2, width, height)
}
