package com.rainbowdev.pocket.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LensGeometryTest {
    /** A picture 1000 × 400 pixels, letterboxed 100 from the left and 50 from the top. */
    private val picture = Placement(left = 100f, top = 50f, width = 1000f, height = 400f)

    private fun lens(across: Float, down: Float, zoom: LensZoom = LensZoom.X2, size: LensSize = LensSize.DEFAULT) =
        LensGeometry(picture, zoom, LensPlace(across, down), size)

    /** The sizes to try: the smallest, the first, the biggest, and a tall narrow one. */
    private val sizes = listOf(
        LensSize(LensSize.WIDTHS.start, LensSize.HEIGHTS.start), LensSize.DEFAULT,
        LensSize(LensSize.WIDTHS.endInclusive, LensSize.HEIGHTS.endInclusive), LensSize(0.4f, 0.5f)
    )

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
        for (zoom in LensZoom.entries) for (size in sizes) {
            val where = "${zoom.label}, $size"
            val first = lens(0f, 0f, zoom, size).strip
            assertEquals("$where: the first column", 0f, first.left, 1e-6f)
            assertEquals("$where: the first line", 0f, first.top, 1e-6f)
            val last = lens(1f, 1f, zoom, size).strip
            assertEquals("$where: the last column", 1f, last.left + last.width, 1e-5f)
            assertEquals("$where: the last line", 1f, last.top + last.height, 1e-5f)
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
        for (zoom in LensZoom.entries) for (size in sizes) for (step in 0..20) {
            val t = step / 20f
            val geometry = lens(t, 1f - t, zoom, size)
            val covered = geometry.lens
            val strip = geometry.strip
            val stripLeft = picture.left + strip.left * picture.width
            val stripTop = picture.top + strip.top * picture.height
            val where = "${zoom.label}, $size, at $t"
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

    @Test
    fun theHandleResizesTheLensWithinItsLimits() {
        val geometry = lens(0.5f, 0.5f)
        // 1000 × 400 picture: 100 across is a tenth, 40 away from the lens a tenth.
        val bigger = geometry.resizedBy(100f, 40f)
        assertEquals(0.7f, bigger.width, 1e-5f)
        assertEquals(0.35f, bigger.height, 1e-5f)
        assertEquals("no smaller than the limits", LensSize(LensSize.WIDTHS.start, LensSize.HEIGHTS.start), geometry.resizedBy(-5000f, -5000f))
        assertEquals("no bigger than the limits", LensSize(LensSize.WIDTHS.endInclusive, LensSize.HEIGHTS.endInclusive), geometry.resizedBy(5000f, 5000f))
    }

    @Test
    fun aResizedLensStaysOnThePicture() {
        for (size in sizes) for (step in 0..10) {
            val t = step / 10f
            val box = lens(t, t, size = size).lens
            assertTrue("$size at $t: inside across", box.left >= picture.left - 0.01f && box.left + box.width <= picture.left + picture.width + 0.01f)
            assertTrue("$size at $t: inside down", box.top >= picture.top - 0.01f && box.top + box.height <= picture.top + picture.height + 0.01f)
        }
    }

    @Test
    fun theRoomBelowTheLensIsWhatsLeftOfThePicture() {
        assertEquals("at the top, all but the lens's 100", 300f, lens(0f, 0f).roomBelow, 0.01f)
        assertEquals("at the bottom, none: its tabs go over it", 0f, lens(0f, 1f).roomBelow, 0.01f)
    }

    @Test
    fun theLensIsNeverNarrowerThanItsControlsNeed() {
        // Controls needing 500 of the picture's 1000 pixels across: the smallest size is drawn 500 wide.
        val room = LensControlsRoom(width = 500f, height = 0f)
        val narrow = LensGeometry(picture, LensZoom.X2, LensPlace(0f, 0f), LensSize(LensSize.WIDTHS.start, 0.25f), room)
        assertEquals(500f, narrow.lens.width, 0.01f)
        assertEquals("its strip is that width, magnified", 0.25f, narrow.strip.width, 1e-5f)
        assertEquals("a resize starts from the width drawn: no dead stretch", 0.6f, narrow.resizedBy(100f, 0f).width, 1e-5f)
        val wide = LensGeometry(picture, LensZoom.X2, LensPlace(0f, 0f), LensSize(1f, 0.25f), LensControlsRoom(width = 5000f, height = 0f))
        assertEquals("never wider than it may be, whatever its controls ask", LensSize.LARGEST * 1000f, wide.lens.width, 0.01f)
    }

    @Test
    fun atItsTallestTheLensLeavesRoomForItsControlsAndToSlide() {
        // Controls needing 40 of the picture's 400 pixels down: the lens is at most LARGEST of the 360 left.
        val room = LensControlsRoom(width = 0f, height = 40f)
        val tallest = LensSize.LARGEST * 360f
        val top = LensGeometry(picture, LensZoom.X2, LensPlace(0f, 0f), LensSize(1f, 1f), room)
        assertEquals(tallest, top.lens.height, 0.01f)
        assertTrue("at the top, the controls fit under it", top.roomBelow >= 40f)
        val bottom = LensGeometry(picture, LensZoom.X2, LensPlace(0f, 1f), LensSize(1f, 1f), room)
        assertTrue("at the bottom, they fit over it", bottom.lens.top - picture.top >= 40f)
        assertEquals("its strip is the height drawn, magnified", tallest / 400f / 2f, top.strip.height, 1e-5f)
        assertEquals("a resize starts from the height drawn", (tallest - 40f) / 400f, top.resizedBy(0f, -40f).height, 1e-5f)
    }

    @Test
    fun atItsBiggestTheLensCanStillSlideToEveryEdge() {
        val room = LensControlsRoom(width = 300f, height = 40f)
        val biggest = LensSize(1f, 1f)
        val first = LensGeometry(picture, LensZoom.X2, LensPlace(0f, 0f), biggest, room)
        val last = LensGeometry(picture, LensZoom.X2, LensPlace(1f, 1f), biggest, room)
        val slack = 1f - LensSize.LARGEST
        assertTrue("room to slide across", last.lens.left - first.lens.left >= slack * picture.width - 0.01f)
        assertTrue("and down", last.lens.top - first.lens.top >= slack * (picture.height - 40f) - 0.01f)
        assertEquals("sliding reaches the first column", 0f, first.strip.left, 1e-6f)
        assertEquals("and the last", 1f, last.strip.left + last.strip.width, 1e-5f)
    }

    @Test
    fun theControlsGoUnderTheLensWhenTheyFitElseOverIt() {
        val room = LensControlsRoom(width = 0f, height = 40f)
        val high = LensGeometry(picture, LensZoom.X2, LensPlace(0f, 0f), LensSize.DEFAULT, room).controlsPlace(tabHeight = 32f, overlap = 2f)
        assertTrue("room under it: there, where the hand rests", high.under)
        val low = LensGeometry(picture, LensZoom.X2, LensPlace(0f, 1f), LensSize.DEFAULT, room).controlsPlace(tabHeight = 32f, overlap = 2f)
        assertFalse("none under it: over it", low.under)
    }

    @Test
    fun theControlsAreAlwaysWhollyOnThePicture() {
        // A tall lens part way down has some room above and below it, too little either side.
        val tabHeight = 32f
        for (room in listOf(LensControlsRoom.NONE, LensControlsRoom(width = 200f, height = 40f))) {
            for (size in sizes + LensSize(1f, 1f)) for (step in 0..20) {
                val t = step / 20f
                val controls = LensGeometry(picture, LensZoom.X2, LensPlace(t, t), size, room).controlsPlace(tabHeight, overlap = 2f)
                val where = "$size at $t, $room"
                assertTrue("$where: not off the picture's top (${controls.top})", controls.top >= picture.top - 0.01f)
                assertTrue("$where: not off its bottom", controls.top + tabHeight <= picture.top + picture.height + 0.01f)
            }
        }
    }
}
