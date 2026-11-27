package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ScreenPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MagnifierSettingsUiTest {
    /** The kept setting, counting how often the lens's place is written. */
    private class FakeStore : MagnifierStore {
        override var magnifierZoom: LensZoom? = null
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
    fun aZoomPutsTheLensUpAndOffPutsItAway() {
        magnifier.pick(LensZoom.X2_5)
        assertEquals(LensZoom.X2_5, shown.current.zoom)
        assertEquals("kept for the next run", LensZoom.X2_5, store.magnifierZoom)
        magnifier.pick(null)
        assertNull(shown.current.zoom)
        assertNull(store.magnifierZoom)
    }

    @Test
    fun theLensFollowsTheGripAndIsKeptWhereItWasLetGo() {
        magnifier.pick(LensZoom.X2)
        magnifier.moveTo(LensPlace(0.2f, 0.9f))
        magnifier.moveTo(LensPlace(0.1f, 1f))
        assertEquals(LensPlace(0.1f, 1f), shown.current.place)
        assertEquals("not kept at every step of a drag", 0, store.placesKept)
        magnifier.keep()
        assertEquals(LensPlace(0.1f, 1f), store.lensPlace)
        assertEquals(1, store.placesKept)
    }

    @Test
    fun theLensComesBackWhereItWas() {
        magnifier.pick(LensZoom.X3)
        magnifier.moveTo(LensPlace(0f, 0f))
        magnifier.keep()
        magnifier.pick(null)
        val nextRun = MagnifierSettingsUi.shown(store)
        assertNull("OFF stays off", nextRun.zoom)
        magnifier.pick(LensZoom.X3)
        assertEquals("up again where it was left", LensPlace(0f, 0f), shown.current.place)
        assertEquals(LensPlace(0f, 0f), MagnifierSettingsUi.shown(store).place)
    }

    @Test
    fun theHandleResizesTheLensAndItsKeptWhenLetGo() {
        magnifier.pick(LensZoom.X2)
        magnifier.resizeTo(LensSize(0.8f, 0.4f))
        assertEquals(LensSize(0.8f, 0.4f), shown.current.size)
        assertEquals("not kept mid-drag", LensSize.DEFAULT, store.lensSize)
        magnifier.keep()
        assertEquals(LensSize(0.8f, 0.4f), store.lensSize)
        assertEquals("and comes up that size next run", LensSize(0.8f, 0.4f), MagnifierSettingsUi.shown(store).size)
    }
}
