package com.rainbowdev.pocket.saves

import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailWidthTest {
    @Test fun `the Apple II's save picture is 280 by 192`() {
        assertEquals(280, thumbnailWidth(560, 384))
    }

    @Test fun `the IIgs's keeps its shape, wider, not squashed`() {
        assertEquals(293, thumbnailWidth(704, 462))
    }
}
