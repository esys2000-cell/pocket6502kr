package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.amiga.AmigaOnPc.Companion.DRIVE_LIGHT
import com.rainbowdev.pocket.amiga.AmigaOnPc.Companion.FPS
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * FAST LOADING on the Amiga: while the drive light is on, the host tells
 * Amiberry it's fast-forwarding, and it stops keeping time, so the load
 * runs flat out; with the light off, it's back at its own 50 frames a
 * second. Speedball 2 loads from its disk for its first half minute or so.
 */
@Category(PcHostTest::class)
class AmigaFastLoadingTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun aLoadRunsFlatOutAndPlayAtTheAmigasSpeed() {
        amiga.kickstart("kick13.rom", `as` = "kick13.rom")
        amiga.start("A500", amiga.disk("speedball2.adf"), loadingLights = setOf(DRIVE_LIGHT))
        amiga.process.setFastLoading(true)

        // Half-second samples, sorted by whether the light was on throughout or off throughout.
        val loading = mutableListOf<Double>()
        val playing = mutableListOf<Double>()
        val until = System.currentTimeMillis() + 90_000
        while (System.currentTimeMillis() < until && (loading.size < 3 || playing.size < 3)) {
            val onBefore = amiga.driveLightOn()
            val perSecond = amiga.framesIn(500) * 2.0
            val onAfter = amiga.driveLightOn()
            if (onBefore && onAfter) loading += perSecond
            if (!onBefore && !onAfter) playing += perSecond
        }
        assertTrue("half seconds with the drive light on: $loading", loading.size >= 3)
        assertTrue("half seconds with it off: $playing", playing.size >= 3)
        assertTrue("frames a second while loading, $loading: not flat out", loading.max() > FPS * 2.0)
        assertTrue("frames a second while not, $playing: not the Amiga's own $FPS", playing.median() < FPS * 1.2)
    }

    private fun List<Double>.median(): Double = sorted()[size / 2]
}
