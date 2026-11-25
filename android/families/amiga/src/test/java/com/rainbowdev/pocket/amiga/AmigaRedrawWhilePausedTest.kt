package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * A picture the core draws (VIEW → VIDEO's palettes) drawn again while the
 * machine is paused under VIEW's menu ([com.rainbowdev.pocket.libretro.EngineProcess.drawWhilePaused]),
 * on PUAE, which puts a state back only as its next frame starts: flipped
 * fifty times, after the menu the Amiga has counted only for the frames it
 * really ran; a state saved meanwhile is the paused one.
 */
@Category(PcHostTest::class)
class AmigaRedrawWhilePausedTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun aRedrawWhilePausedPutsTheAmigaBack() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        amiga.start(AmigaModel.A500, amiga.disk("screen.adf", StandardScreenDisk.adf(AmigaTv.PAL)))
        // The disk's screen, not Kickstart's white one before it: its program is counting.
        eventually(timeoutMs = 30_000) {
            amiga.process.snapshotFrame(FrameCrop.NONE)?.takeIf { f -> f[2] and 0xFFFFFF != 0xFFFFFF && f.drop(2).any { it and 0xFFFFFF == 0xFFFFFF } }
        }
        val perFrame = countsPerFrame()
        amiga.process.setPaused(true)
        Thread.sleep(200)
        val pausedCount = counter()
        val pausedFrames = PcHost.framesRun()
        val drawing = System.nanoTime()
        repeat(REDRAWS) { amiga.process.drawWhilePaused() }
        println("drawn again in place in ${(System.nanoTime() - drawing) / 1_000_000 / REDRAWS} ms each")
        assertEquals("a state saved now is the paused one", SaveStateResult.Done,
            amiga.process.saveState(File(amiga.saves, "paused.state").path))
        amiga.process.setPaused(false)
        Thread.sleep(300)
        amiga.process.setPaused(true)
        val ran = PcHost.framesRun() - pausedFrames
        val counted = counter() - pausedCount
        assertTrue("$counted counted over the $ran frames run (about $perFrame each): the $REDRAWS redraws added none",
            counted < (ran + REDRAWS / 2) * perFrame)
    }

    /** How far the disk's program counts in one frame, over a second of running. */
    private fun countsPerFrame(): Long {
        val (count, frames) = counter() to PcHost.framesRun()
        Thread.sleep(1_000)
        return (counter() - count) / (PcHost.framesRun() - frames)
    }

    private fun counter(): Long = checkNotNull(amiga.long(StandardScreenDisk.COUNTER_AT)) { "the disk's counter" }

    private companion object {
        /** VIEW → VIDEO flipped this often under the menu: a second's worth of frames, were each to move the Amiga on. */
        const val REDRAWS = 50
    }
}
