package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PictureShapeTest {
    @Test
    fun squarePixelsMakeTheFramesShape() {
        assertEquals(560f / 384, PictureShape(FrameSize(560, 384), 1f).aspect, 1e-6f)
    }

    @Test
    fun narrowPixelsMakeANarrowerPicture() {
        assertEquals(320 * 0.75f / 200, PictureShape(FrameSize(320, 200), 0.75f).aspect, 1e-6f)
    }
}
