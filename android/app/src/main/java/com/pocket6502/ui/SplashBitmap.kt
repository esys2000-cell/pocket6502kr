package com.pocket6502.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.pocket6502.core.Pocket6502Constants

/**
 * The picture shown before a machine runs: [splashResource] fitted, centred,
 * on black, at the Apple's screen size. Black only, if it can't be decoded.
 */
fun createSplashBitmap(resources: Resources, splashResource: Int): Bitmap {
    val bmp = Bitmap.createBitmap(
        Pocket6502Constants.VIEWPORT_WIDTH, Pocket6502Constants.VIEWPORT_HEIGHT, Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.BLACK)
    val source = BitmapFactory.decodeResource(resources, splashResource) ?: return bmp
    try {
        val scale = minOf(bmp.width.toFloat() / source.width, bmp.height.toFloat() / source.height)
        val renderedWidth = source.width * scale
        val renderedHeight = source.height * scale
        val destination = RectF(
            (bmp.width - renderedWidth) / 2f,
            (bmp.height - renderedHeight) / 2f,
            (bmp.width + renderedWidth) / 2f,
            (bmp.height + renderedHeight) / 2f
        )
        canvas.drawBitmap(source, null, destination, Paint(Paint.FILTER_BITMAP_FLAG))
    } finally {
        source.recycle()
    }
    return bmp
}
