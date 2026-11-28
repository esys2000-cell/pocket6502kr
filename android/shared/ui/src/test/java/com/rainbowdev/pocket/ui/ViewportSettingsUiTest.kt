package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ScreenPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewportSettingsUiTest {
    private val store = object : ViewportStore {
        override var gameViewportScale = 0.8f
    }
    private val shown = ScreenPart.of(ViewportSettingsUi.shown(store))
    private val viewport = ViewportSettingsUi(shown, store)

    @Test
    fun itStartsAtTheKeptSizeLocked() {
        assertEquals(0.8f, shown.current.scale)
        assertFalse("VIEWPORT starts LOCKED", shown.current.resizing)
    }

    @Test
    fun viewportTogglesEditAndThePadlockLocks() {
        viewport.toggleResizing()
        assertTrue(shown.current.resizing)
        viewport.stopResizing()
        assertFalse(shown.current.resizing)
        viewport.toggleResizing()
        viewport.toggleResizing()
        assertFalse("tapped twice: LOCKED again", shown.current.resizing)
    }

    @Test
    fun aPinchResizesWithinTheRangeAndIsKeptAsItGoes() {
        viewport.pinch(0.5f)
        assertEquals("no smaller than the range allows", VIEWPORT_SCALE_RANGE.start, shown.current.scale)
        assertEquals("kept at once, so closing mid-pinch keeps it", VIEWPORT_SCALE_RANGE.start, store.gameViewportScale)
        viewport.pinch(10f)
        assertEquals("no bigger than FIT", 1f, shown.current.scale)
        assertEquals(1f, store.gameViewportScale)
    }

    @Test
    fun fitMakesItAsBigAsItGoes() {
        viewport.fit()
        assertEquals(1f, shown.current.scale)
        assertEquals(1f, store.gameViewportScale)
    }

    @Test
    fun aSaveStatesSizeIsPutBackWithinTheRange() {
        viewport.restore(0.7f)
        assertEquals(0.7f, shown.current.scale)
        assertEquals(0.7f, store.gameViewportScale)
        viewport.restore(1.25f)
        assertEquals("an old save's out-of-range size is brought in", 1f, shown.current.scale)
    }
}
