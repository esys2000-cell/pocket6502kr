package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.PictureShape
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a frame goes on the surface ([picturePlacement]): its own shape, centred in the picture area, which never moves. */
class PicturePlacementTest {
    /** A 4:3 area of 640 × 512 frames, their pixels 16:15. */
    private val shape = PictureShape(FrameSize(640, 512), 4f / 3f * 512 / 640)

    @Test
    fun aFrameOfThePicturesShapeFillsTheArea() {
        assertEquals("a 4:3 surface: all of it", Placement(0f, 0f, 800f, 600f), picturePlacement(shape, 640, 512, 800, 600))
        assertEquals("a wider surface: the area centred, the same as before frames could differ",
            Placement(100f, 0f, 800f, 600f), picturePlacement(shape, 640, 512, 1000, 600))
    }

    @Test
    fun aWiderFrameFitsAcrossTheAreaCentred() {
        // 688 × 440 at 16:15 pixels is 1.667 wide to 1 high: the area's full width, centred top to bottom.
        val placed = picturePlacement(shape, 688, 440, 800, 600)
        assertEquals(800f, placed.width, 0.01f)
        assertEquals(800f / (688 * shape.pixelAspect / 440), placed.height, 0.01f)
        assertEquals("centred", (600 - placed.height) / 2, placed.top, 0.01f)
    }

    @Test
    fun aNarrowerFrameFitsDownTheAreaCentred() {
        val placed = picturePlacement(shape, 320, 512, 800, 600)
        assertEquals(600f, placed.height, 0.01f)
        assertEquals("centred", (800 - placed.width) / 2, placed.left, 0.01f)
    }

    @Test
    fun noFrameYetIsTheArea() {
        assertEquals(Placement(0f, 0f, 800f, 600f), picturePlacement(shape, 0, 0, 800, 600))
    }
}
