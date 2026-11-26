package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.FrameCut
import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * VIEW → BORDER on [model] ([AmigaMachine.border]), with the Amiga showing
 * its TV's standard screen, white on a black border ([StandardScreenDisk]),
 * at its TV's frames a second: on, PUAE's whole frame, the screen in it;
 * off, the frame cut to the window PUAE reports for it (patch 0002), the
 * standard screen and nothing else, at once, the Amiga paused and unmoved.
 * One class for each TV, as the PC host takes one game a JVM.
 */
abstract class AmigaBorderTest(private val model: AmigaModel) {
    @get:Rule val amiga = AmigaOnPc()
    private val machine = AmigaMachine()

    @Test
    fun theBorderOffIsTheGamesWindowShownAtOnceEvenPaused() {
        val tv = model.tv
        amiga.kickstart("kick13.rom", model)
        amiga.start(model, amiga.disk("screen.adf", StandardScreenDisk.adf(tv)))
        // The disk's screen, not Kickstart's white one before it: a black border round white.
        val whole = eventually(timeoutMs = 30_000) { frame()?.takeIf { !white(it.pixels().first()) && it.pixels().any(::white) } }
        assertEquals("BORDER on: PUAE's whole $tv frame", tv.frame.width to tv.frame.height, whole[0] to whole[1])
        val screen = tv.standardScreen
        assertEquals("the $tv standard screen in it", screen.width * screen.height, whole.pixels().count(::white))
        val perSecond = amiga.framesIn(PACE_MS) * 1000.0 / PACE_MS
        assertTrue("$perSecond frames a second: not a $tv Amiga's ${amiga.fps}", perSecond in amiga.fps * 0.9..amiga.fps * 1.1)

        // Under VIEW's menu the machine is paused: the frame already there is cut to the
        // window PUAE reported for it (patch 0002), no frame run, the Amiga unmoved.
        amiga.process.setPaused(true)
        Thread.sleep(200)
        val pausedCount = counter()
        val pausedFrames = PcHost.framesRun()
        val cropped = checkNotNull(amiga.process.snapshotFrame(FrameCut.ToScreen)) { "a frame" }
        assertEquals("BORDER off: the $tv standard screen", screen.width to screen.height, cropped[0] to cropped[1])
        assertEquals("every pixel the screen's", screen.width * screen.height, cropped.pixels().count(::white))
        assertEquals("the picture area: the standard screen", screen, machine.border.hiddenScreen(model))
        assertEquals("no frame run for it", pausedFrames, PcHost.framesRun())
        assertEquals("the Amiga didn't move on", pausedCount, counter())
        amiga.process.setPaused(false)
    }

    private fun frame(): IntArray? = amiga.process.snapshotFrame(FrameCrop.NONE)

    private fun counter(): Long = checkNotNull(amiga.long(StandardScreenDisk.COUNTER_AT)) { "the disk's counter" }

    /** A grab's pixels, after its width and height. */
    private fun IntArray.pixels(): List<Int> = drop(2)

    private fun white(argb: Int): Boolean = argb and 0xFFFFFF == 0xFFFFFF

    private companion object {
        /** Long enough that a frame more or less is under a tenth. */
        const val PACE_MS = 2000L
    }
}

/** [AmigaBorderTest] on the European A500. */
@Category(PcHostTest::class)
class AmigaPalBorderTest : AmigaBorderTest(AmigaModel.A500)

/** [AmigaBorderTest] on the American A500: its 200-line screen, 60 frames a second. */
@Category(PcHostTest::class)
class AmigaNtscBorderTest : AmigaBorderTest(AmigaModel.A500_NTSC)
