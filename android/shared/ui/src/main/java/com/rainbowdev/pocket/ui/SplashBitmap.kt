package com.rainbowdev.pocket.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * The picture shown before a machine runs: [splashResource] whole, in its
 * own shape. The renderer scales it to cover the machine's picture and the
 * picture's edges trim it. Null if it can't be decoded.
 */
fun createSplashBitmap(resources: Resources, splashResource: Int): Bitmap? =
    BitmapFactory.decodeResource(resources, splashResource)
