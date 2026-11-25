package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The host keeps the Amiga's time: PUAE runs a frame as fast as it can, and
 * the host holds it to a PAL Amiga's 50 frames a second; after a pause it
 * carries on at that rate, not racing to make up the time it was stopped.
 */
@Category(PcHostTest::class)
class AmigaPacingTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun theAmigaRunsAtItsOwnSpeedAndAPauseDoesntMakeItRaceAfter() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        amiga.start(AmigaModel.A500, amiga.disk("speedball2.adf"))
        eventually(timeoutMs = 30_000) { amiga.framesIn(200).takeIf { it > 0 } }

        assertAtItsOwnSpeed(amiga.framesIn(SECONDS * 1000), "running")

        amiga.process.setPaused(true)
        Thread.sleep(500)
        assertEquals("frames while paused", 0, amiga.framesIn(PAUSE_MS))

        amiga.process.setPaused(false)
        assertAtItsOwnSpeed(amiga.framesIn(SECONDS * 1000), "after a ${PAUSE_MS / 1000} s pause")
    }

    /** About the model's frames a second: well above, the core would be running unpaced. */
    private fun assertAtItsOwnSpeed(frames: Long, doing: String) {
        val perSecond = frames.toDouble() / SECONDS
        assertTrue("$perSecond frames a second $doing: not the Amiga's ${amiga.fps}", perSecond in amiga.fps * 0.8..amiga.fps * 1.2)
    }

    private companion object {
        const val SECONDS = 4L
        const val PAUSE_MS = 3000L
    }
}
