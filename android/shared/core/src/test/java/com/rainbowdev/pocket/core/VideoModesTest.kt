package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class VideoModesTest {
    private val modes = OrbVideoMode.MODES

    @Test
    fun aKeptIndexNamesItsMode() {
        assertEquals(OrbVideoMode.TV, modes.of(OrbVideoMode.TV.index))
        assertEquals(OrbVideoMode.TV, modes.keptOrDefault(OrbVideoMode.TV.index))
    }

    @Test
    fun nothingKeptOrAnIndexOfNoneOfThemShowsTheDefault() {
        assertNull("no Orb mode is 3", modes.of(3))
        assertEquals("nothing kept yet", OrbVideoMode.SHARP, modes.keptOrDefault(null))
        assertEquals("another machine's number, from before each kept its own", OrbVideoMode.SHARP, modes.keptOrDefault(3))
    }

    @Test
    fun theDefaultIsOneOfTheModes() {
        assertThrows(IllegalArgumentException::class.java) {
            VideoModes(OrbVideoMode.entries, KitVideoMode.LCD, "video_mode")
        }
    }

    @Test
    fun twoModesCantShareAnIndex() {
        val twin = object : VideoModeChoice {
            override val index = OrbVideoMode.TV.index
            override val label = "TWIN"
        }
        assertThrows(IllegalArgumentException::class.java) {
            VideoModes(OrbVideoMode.entries + twin, OrbVideoMode.SHARP, "video_mode")
        }
    }
}
