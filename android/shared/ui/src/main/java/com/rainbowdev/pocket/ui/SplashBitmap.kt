package com.rainbowdev.pocket.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * The picture shown before a machine runs: the middle of [splashResource] in
 * the shape of the machine's picture ([aspect], its width over its height),
 * so it fills the picture's place as a frame does, trimmed at the edges.
 * Null if it can't be decoded.
 */
fun createSplashBitmap(resources: Resources, splashResource: Int, aspect: Float): Bitmap? {
    val source = BitmapFactory.decodeResource(resources, splashResource) ?: return null
    val width = minOf(source.width, (source.height * aspect).toInt()).coerceAtLeast(1)
    val height = minOf(source.height, (width / aspect).toInt()).coerceAtLeast(1)
    val middle = Bitmap.createBitmap(source, (source.width - width) / 2, (source.height - height) / 2, width, height)
    if (middle !== source) source.recycle()
    return middle
}
