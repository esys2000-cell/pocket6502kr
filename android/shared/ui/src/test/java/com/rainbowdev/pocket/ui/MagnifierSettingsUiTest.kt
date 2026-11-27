package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ScreenPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MagnifierSettingsUiTest {
    /** The kept setting, counting how often the lens's place is written. */
    private class FakeStore : MagnifierStore {
        override var magnifierOn = false
        override var magnifierZoom = LensZoom.DEFAULT
        override var lensPlace: LensPlace = LensPlace.MIDDLE
            set(value) { field = value; placesKept++ }
        override var lensSize: LensSize = LensSize.DEFAULT
        var placesKept = 0
            private set
    }

    private val store = FakeStore()
    private val shown = ScreenPart.of(MagnifierSettingsUi.shown(store))
    private val magnifier = MagnifierSettingsUi(shown, store)

    @Test
    fun viewTurnsTheLensOnAndOff() {
        assertFalse("OFF until turned on", shown.current.on)
        magnifier.toggle()
        assertTrue(shown.current.on)
        assertTrue("kept for the next run", store.magnifierOn)
        magnifier.toggle()
        assertFalse(shown.current.on)
        assertFalse(store.magnifierOn)
    }

    @Test
    fun minusAndPlusStepThroughTheZoomsAndStopAtTheEnds() {
        magnifier.toggle()
        magnifier.zoomIn()
        assertEquals(LensZoom.X2_5, shown.current.zoom)
        assertEquals("kept at once", LensZoom.X2_5, store.magnifierZoom)
        repeat(10) { magnifier.zoomIn() }
        assertEquals("no further than the biggest", LensZoom.X4, shown.current.zoom)
        repeat(10) { magnifier.zoomOut() }
        assertEquals("no further than the smallest", LensZoom.X1_5, shown.current.zoom)
        assertEquals(LensZoom.X1_5, store.magnifierZoom)
    }

    @Test
    fun theLensComesBackAtItsZoomPlaceAndSize() {
        magnifier.toggle()
        magnifier.zoomIn()
        magnifier.moveTo(LensPlace(0f, 0f))
        magnifier.resizeTo(LensSize(0.8f, 0.4f))
        magnifier.keep()
        magnifier.toggle()
        val nextRun = MagnifierSettingsUi.shown(store)
        assertEquals("OFF stays off", false, nextRun.on)
        assertEquals(MagnifierUi(on = false, zoom = LensZoom.X2_5, place = LensPlace(0f, 0f), size = LensSize(0.8f, 0.4f)), nextRun)
    }

    @Test
    fun aDragShowsAsItGoesAndIsKeptWhenLetGo() {
        magnifier.toggle()
        magnifier.moveTo(LensPlace(0.2f, 0.9f))
        magnifier.resizeTo(LensSize(0.7f, 0.3f))
        assertEquals(LensPlace(0.2f, 0.9f), shown.current.place)
        assertEquals(LensSize(0.7f, 0.3f), shown.current.size)
        assertEquals("not kept mid-drag", 0, store.placesKept)
        assertEquals(LensSize.DEFAULT, store.lensSize)
        magnifier.keep()
        assertEquals(1, store.placesKept)
        assertEquals(LensPlace(0.2f, 0.9f), store.lensPlace)
        assertEquals(LensSize(0.7f, 0.3f), store.lensSize)
    }
}
