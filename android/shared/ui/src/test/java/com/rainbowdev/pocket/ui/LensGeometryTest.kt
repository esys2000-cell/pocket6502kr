package com.rainbowdev.pocket.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LensGeometryTest {
    /** A picture 1000 × 400 pixels, letterboxed 100 from the left and 50 from the top. */
    private val picture = Placement(left = 100f, top = 50f, width = 1000f, height = 400f)

    private fun lens(across: Float, down: Float, zoom: LensZoom = LensZoom.X2) =
        LensGeometry(picture, zoom, LensPlace(across, down))

    @Test
    fun theLensIsWideAndStaysOnThePicture() {
        val topLeft = lens(0f, 0f).lens
        assertEquals(Placement(100f, 50f, 600f, 100f), topLeft)
        val bottomRight = lens(1f, 1f).lens
        assertEquals("its right edge on the picture's", 1100f, bottomRight.left + bottomRight.width, 0.01f)
        assertEquals("its bottom edge on the picture's", 450f, bottomRight.top + bottomRight.height, 0.01f)
    }

    @Test
    fun atEachEdgeTheStripReachesTheFramesEdge() {
        for (zoom in LensZoom.entries) {
            val first = lens(0f, 0f, zoom).strip
            assertEquals("${zoom.label}: the first column", 0f, first.left, 1e-6f)
            assertEquals("${zoom.label}: the first line", 0f, first.top, 1e-6f)
            val last = lens(1f, 1f, zoom).strip
            assertEquals("${zoom.label}: the last column", 1f, last.left + last.width, 1e-6f)
            assertEquals("${zoom.label}: the last line", 1f, last.top + last.height, 1e-6f)
        }
    }

    @Test
    fun theStripIsMagnifiedByTheZoom() {
        val geometry = lens(0.3f, 0.7f, LensZoom.X3)
        assertEquals("lens width / strip width in picture pixels", 3f, geometry.lens.width / (geometry.strip.width * picture.width), 1e-4f)
        assertEquals(3f, geometry.lens.height / (geometry.strip.height * picture.height), 1e-4f)
    }

    @Test
    fun theStripIsAlwaysPartOfWhatTheLensCovers() {
        for (zoom in LensZoom.entries) for (step in 0..20) {
            val t = step / 20f
            val geometry = lens(t, 1f - t, zoom)
            val covered = geometry.lens
            val strip = geometry.strip
            val stripLeft = picture.left + strip.left * picture.width
            val stripTop = picture.top + strip.top * picture.height
            val where = "${zoom.label} at $t"
            assertTrue("$where: not left of the lens", stripLeft >= covered.left - 0.01f)
            assertTrue("$where: not right of it", stripLeft + strip.width * picture.width <= covered.left + covered.width + 0.01f)
            assertTrue("$where: not above it", stripTop >= covered.top - 0.01f)
            assertTrue("$where: not below it", stripTop + strip.height * picture.height <= covered.top + covered.height + 0.01f)
        }
    }

    @Test
    fun aTouchOnTheLensSeesWhatItShowsThere() {
        val geometry = lens(0f, 0f, LensZoom.X2)
        // The lens's middle shows the strip's middle: at 2× from the top left, the frame's (0.15, 0.0625).
        val (x, y) = geometry.seenAt(geometry.lens.left + 300f, geometry.lens.top + 50f)
        assertEquals(100f + 0.15f * 1000f, x, 0.01f)
        assertEquals(50f + 0.0625f * 400f, y, 0.01f)
        val (cornerX, cornerY) = geometry.seenAt(geometry.lens.left, geometry.lens.top)
        assertEquals("the lens's corner shows the frame's corner here", 100f, cornerX, 0.01f)
        assertEquals(50f, cornerY, 0.01f)
    }

    @Test
    fun aTouchOffTheLensSeesThePointItself() {
        val geometry = lens(0f, 0f)
        assertFalse(geometry.covers(900f, 300f))
        assertEquals(900f to 300f, geometry.seenAt(900f, 300f))
    }

    @Test
    fun theGripMovesTheLensByItsTravelAndKeepsItOnThePicture() {
        val geometry = lens(0.5f, 0.5f)
        // Travel: 400 across (1000 - 600), 300 down (400 - 100).
        assertEquals(LensPlace(0.75f, 0.25f), geometry.movedBy(100f, -75f))
        assertEquals("pushed past the edge, it stops there", LensPlace(1f, 0f), geometry.movedBy(5000f, -5000f))
    }
}
