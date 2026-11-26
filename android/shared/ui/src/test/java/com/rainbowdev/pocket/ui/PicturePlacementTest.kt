package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.PictureShape
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a frame goes on the surface ([picturePlacement]), its own shape centred in the picture area, which never moves, and the touch mouse's scale from it ([pictureScale]). */
class PicturePlacementTest {
    /** A 4:3 area of 640 × 512 frames, their pixels 16:15. */
    private val shape = PictureShape(FrameSize(640, 512), 4f / 3f * 512 / 640)

    @Test
    fun aFrameOfThePicturesShapeFillsTheArea() {
        assertEquals("a 4:3 surface: all of it", Placement(0f, 0f, 800f, 600f), picturePlacement(shape, 640, 512, 800f, 600f))
        assertEquals("a wider surface: the area centred, the same as before frames could differ",
            Placement(100f, 0f, 800f, 600f), picturePlacement(shape, 640, 512, 1000f, 600f))
    }

    @Test
    fun aWiderFrameFitsAcrossTheAreaCentred() {
        // 688 × 440 at 16:15 pixels is 1.667 wide to 1 high: the area's full width, centred top to bottom.
        val placed = picturePlacement(shape, 688, 440, 800f, 600f)
        assertEquals(800f, placed.width, 0.01f)
        assertEquals(800f / (688 * shape.pixelAspect / 440), placed.height, 0.01f)
        assertEquals("centred", (600 - placed.height) / 2, placed.top, 0.01f)
    }

    @Test
    fun aNarrowerFrameFitsDownTheAreaCentred() {
        val placed = picturePlacement(shape, 320, 512, 800f, 600f)
        assertEquals(600f, placed.height, 0.01f)
        assertEquals("centred", (800 - placed.width) / 2, placed.left, 0.01f)
    }

    @Test
    fun noFrameYetIsTheArea() {
        assertEquals(Placement(0f, 0f, 800f, 600f), picturePlacement(shape, 0, 0, 800f, 600f))
    }

    @Test
    fun theScaleAcrossAndDownFollowsThePixelsShape() {
        // 320x200 at 0.75 is 240:200; in 480x600 it's drawn 480x400.
        val narrow = PictureShape(FrameSize(320, 200), 0.75f)
        val scale = pictureScale(narrow, narrow.frame, 480f, 600f)
        assertEquals(320f / 480, scale.x, 1e-6f)
        assertEquals(200f / 400, scale.y, 1e-6f)
    }

    @Test
    fun aTallerPlaceIsFilledAcrossAWiderOneDown() {
        // 1:1 400x200 in 1000x300: 600x300 drawn, height-limited.
        val wide = PictureShape(FrameSize(400, 200), 1f)
        val scale = pictureScale(wide, wide.frame, 1000f, 300f)
        assertEquals(400f / 600, scale.x, 1e-6f)
        assertEquals(200f / 300, scale.y, 1e-6f)
    }

    @Test
    fun aCroppedFrameMovesTheMouseAtTheSizeItIsDrawn() {
        // 688 x 440 drawn the area's full 800 wide: a finger across the picture crosses 688 frame pixels, not 640.
        val scale = pictureScale(shape, FrameSize(688, 440), 800f, 600f)
        val drawn = picturePlacement(shape, 688, 440, 800f, 600f)
        assertEquals("across the drawn picture, the whole cropped frame", 688f, scale.x * drawn.width, 0.01f)
        assertEquals("down it too", 440f, scale.y * drawn.height, 0.01f)
        assertEquals("not the whole frame's scale", 688f / 800, scale.x, 1e-4f)
    }
}
