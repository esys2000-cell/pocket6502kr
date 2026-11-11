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

    @Test
    fun theScaleAcrossAndDownFollowsThePixelsShape() {
        // 320x200 at 0.75 is 240:200; in 480x600 it's drawn 480x400.
        val scale = PictureShape(FrameSize(320, 200), 0.75f).scaleIn(480f, 600f)
        assertEquals(320f / 480, scale.x, 1e-6f)
        assertEquals(200f / 400, scale.y, 1e-6f)
    }

    @Test
    fun aTallerPlaceIsFilledAcrossAWiderOneDown() {
        // 1:1 400x200 in 1000x300: 600x300 drawn, height-limited.
        val scale = PictureShape(FrameSize(400, 200), 1f).scaleIn(1000f, 300f)
        assertEquals(400f / 600, scale.x, 1e-6f)
        assertEquals(200f / 300, scale.y, 1e-6f)
    }
}
