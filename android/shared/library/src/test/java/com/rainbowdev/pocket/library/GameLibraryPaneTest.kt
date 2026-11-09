package com.rainbowdev.pocket.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLibraryPaneTest {
    /** The top bar count stays short however many titles there are. */
    @Test
    fun titleCountIsCapped() {
        assertEquals("1 TITLE", titleCountText(1))
        assertEquals("0 TITLES", titleCountText(0))
        assertEquals("28 TITLES", titleCountText(28))
        assertEquals("9999 TITLES", titleCountText(9999))
        assertEquals("9999+ TITLES", titleCountText(10000))
        assertEquals("9999+ TITLES", titleCountText(Int.MAX_VALUE))
        assertTrue(titleCountText(Int.MAX_VALUE).length <= 12)
    }
}
