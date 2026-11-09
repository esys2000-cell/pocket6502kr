package com.rainbowdev.pocket.media

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import java.io.OutputStream

/**
 * Opens [uri] for writing from the start, dropping what was there. "wt"
 * truncates; a few providers reject it, so falls back to "w".
 */
fun ContentResolver.openTruncatingOutput(uri: Uri): OutputStream {
    val stream = try {
        openOutputStream(uri, "wt")
    } catch (_: IllegalArgumentException) {
        openOutputStream(uri, "w")
    } catch (_: UnsupportedOperationException) {
        openOutputStream(uri, "w")
    }
    return stream ?: throw IOException("could not open file for writing")
}
