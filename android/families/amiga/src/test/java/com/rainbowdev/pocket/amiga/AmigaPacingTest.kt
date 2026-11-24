package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.amiga.AmigaOnPc.Companion.FPS
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * Amiberry keeps the Amiga's time (FramePacing.CORE): run back to back by
 * the host, its own waits hold it to a PAL Amiga's 50 frames a second; and
 * after a pause it carries on at that rate, not racing to make up the time
 * it was stopped.
 */
@Category(PcHostTest::class)
class AmigaPacingTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun theAmigaRunsAtItsOwnSpeedAndAPauseDoesntMakeItRaceAfter() {
        amiga.kickstart("kick13.rom", `as` = "kick13.rom")
        amiga.start("A500", amiga.disk("speedball2.adf"))
        eventually(timeoutMs = 30_000) { amiga.framesIn(200).takeIf { it > 0 } }

        assertAtItsOwnSpeed(amiga.framesIn(SECONDS * 1000), "running")

        amiga.process.setPaused(true)
        Thread.sleep(500)
        assertEquals("frames while paused", 0, amiga.framesIn(PAUSE_MS))

        amiga.process.setPaused(false)
        assertAtItsOwnSpeed(amiga.framesIn(SECONDS * 1000), "after a ${PAUSE_MS / 1000} s pause")
    }

    /** About FPS a second: the core's own waits pace it; well above, the host's back-to-back frames would show. */
    private fun assertAtItsOwnSpeed(frames: Long, doing: String) {
        val perSecond = frames.toDouble() / SECONDS
        assertTrue("$perSecond frames a second $doing: not the Amiga's $FPS", perSecond in FPS * 0.8..FPS * 1.2)
    }

    private companion object {
        const val SECONDS = 4L
        const val PAUSE_MS = 3000L
    }
}
