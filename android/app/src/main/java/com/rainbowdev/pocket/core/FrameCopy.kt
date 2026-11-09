package com.rainbowdev.pocket.core

/**
 * What [Engine.copyFrame] did. One `Int` underneath, as the native side
 * returns it ((width shl 16) or height when copied, minus that when the
 * bitmap is the wrong size, 0 when there's no frame), so a frame copy
 * allocates nothing.
 */
@JvmInline
value class FrameCopy internal constructor(private val raw: Int) {
    /** The frame is in the bitmap. */
    val copied: Boolean get() = raw > 0

    /** The bitmap isn't the frame's size: recreate it at [size] and copy again. */
    val wrongSize: Boolean get() = raw < 0

    /** The frame's size when [copied] or [wrongSize]; null when there was no frame. */
    val size: FrameSize?
        get() {
            if (raw == 0) return null
            val dims = if (raw < 0) -raw else raw
            return FrameSize(dims ushr 16, dims and 0xFFFF)
        }

    companion object {
        val NONE = FrameCopy(0)

        fun copied(size: FrameSize) = FrameCopy(packed(size))

        fun wrongSize(size: FrameSize) = FrameCopy(-packed(size))

        private fun packed(size: FrameSize) = (size.width shl 16) or size.height
    }
}
