package com.rainbowdev.pocket.saves

import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailWidthTest {
    @Test fun `a 560 by 384 screen's save picture is 280 by 192`() {
        assertEquals(280, thumbnailWidth(560, 384))
    }

    @Test fun `a 704 by 462 screen's keeps its shape, wider, not squashed`() {
        assertEquals(293, thumbnailWidth(704, 462))
    }
}
