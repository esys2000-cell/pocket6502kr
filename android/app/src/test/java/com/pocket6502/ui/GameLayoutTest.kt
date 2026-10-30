package com.pocket6502.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GameLayoutTest {
    // 560×384 picture: aspect 35/24.
    private val toolbar = 36f

    @Test fun `a wide phone, the picture fills the height, strips share the rest`() {
        val l = GameLayout(screenWidth = 800f, screenHeight = 400f, toolbarHeight = toolbar, viewportScale = 1f, keyboardOverPicture = false)
        assertEquals(364f, l.gameHeightDp, 0.01f)
        assertEquals(364f * 35 / 24, l.gameWidthDp, 0.01f)
        assertEquals((800f - l.gameWidthDp) / 2, l.stripWidthDp, 0.01f)
        assertEquals(l.gameWidthDp, l.centerWidthDp, 0.01f)
        assertEquals(0f, l.verticalPaddingDp, 0.01f)
    }

    @Test fun `a narrow screen, the width decides, no strips, picture centred`() {
        val l = GameLayout(screenWidth = 350f, screenHeight = 700f, toolbarHeight = toolbar, viewportScale = 1f, keyboardOverPicture = false)
        assertEquals(240f, l.gameHeightDp, 0.01f)
        assertEquals(0f, l.stripWidthDp, 0.01f)
        assertEquals((700f - 240f - toolbar) / 2, l.verticalPaddingDp, 0.01f)
    }

    @Test fun `a smaller picture makes wider strips`() {
        val l = GameLayout(screenWidth = 800f, screenHeight = 400f, toolbarHeight = toolbar, viewportScale = 0.75f, keyboardOverPicture = false)
        assertEquals(273f, l.gameHeightDp, 0.01f)
        assertEquals((800f - 273f * 35 / 24) / 2, l.stripWidthDp, 0.01f)
        assertEquals((400f - 273f - toolbar) / 2, l.verticalPaddingDp, 0.01f)
    }

    @Test fun `Full keyboard ignores the picture size and uses the whole width`() {
        val l = GameLayout(screenWidth = 800f, screenHeight = 400f, toolbarHeight = toolbar, viewportScale = 0.75f, keyboardOverPicture = true)
        assertEquals(364f, l.gameHeightDp, 0.01f)
        assertEquals(0f, l.stripWidthDp, 0.01f)
        assertEquals(800f, l.centerWidthDp, 0.01f)
        assertEquals(0f, l.verticalPaddingDp, 0.01f)
    }

    @Test fun `the keys showing or not decides, not the mode`() {
        val showing = GameLayout(screenWidth = 800f, screenHeight = 400f, toolbarHeight = toolbar, viewportScale = 0.75f, keyboardOverPicture = true)
        val hidden = GameLayout(screenWidth = 800f, screenHeight = 400f, toolbarHeight = toolbar, viewportScale = 0.75f, keyboardOverPicture = false)
        assertEquals("keys up: biggest picture", 364f, showing.gameHeightDp, 0.01f)
        assertEquals("keys hidden: the user's size, centred", 273f, hidden.gameHeightDp, 0.01f)
        assertEquals((400f - 273f - toolbar) / 2, hidden.verticalPaddingDp, 0.01f)
    }
}
