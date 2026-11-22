package com.rainbowdev.pocket.core

import java.util.Locale

/**
 * A file's size as the screens say it, whatever its size: the one place
 * sizes are written, so no text shows a raw count or "0 MB".
 */
object FileSize {
    /**
     * In the largest unit it reaches: "1 byte", "512 bytes", "140 KB" (whole
     * KB, so a limit of 64 KB and a bit reads "64 KB"), then one decimal,
     * dropped when it's 0: "1.5 MB", "16 MB", "2.1 GB", up to EB.
     */
    fun text(bytes: Long): String {
        require(bytes >= 0) { "a size of $bytes bytes" }
        if (bytes < KIB) return inBytes(bytes)
        if (bytes < KIB * KIB) return "${bytes / KIB} KB"
        var value = bytes / (KIB * KIB).toDouble()
        var unit = 0
        while (value >= KIB && unit < LARGE_UNITS.lastIndex) {
            value /= KIB
            unit++
        }
        val shown = String.format(Locale.ROOT, "%.1f", value).removeSuffix(".0")
        return "$shown ${LARGE_UNITS[unit]}"
    }

    /** Exactly, its thousands grouped: "1 byte", "16,384 bytes" (a ROM's size, to match against a file's). */
    fun inBytes(bytes: Long): String =
        if (bytes == 1L) "1 byte" else String.format(Locale.ROOT, "%,d bytes", bytes)

    private const val KIB = 1024L

    /** From a mebibyte up; a Long can't reach past exbibytes. */
    private val LARGE_UNITS = listOf("MB", "GB", "TB", "PB", "EB")
}
