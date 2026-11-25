package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.FrameCrop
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
 * its TV's standard screen, white on a black border ([StandardScreenDisk]):
 * on, the TV's whole frame, the screen in it; switched off during play,
 * PUAE's crop leaves the standard screen and nothing else. PUAE takes the
 * switch, and FAST LOADING's, during play, the change shown even while
 * paused (one frame drawn, as under VIEW's menu): the Amiga runs on, never reset,
 * at its TV's frames a second. One class for each TV, as the PC host takes
 * one game a JVM.
 */
abstract class AmigaBorderTest(private val model: AmigaModel) {
    @get:Rule val amiga = AmigaOnPc()
    private val machine = AmigaMachine()

    @Test
    fun theBorderOffIsTheGamesWindowAndTheAmigaRunsOnThroughTheSwitch() {
        val tv = model.tv
        amiga.kickstart("kick13.rom", model)
        amiga.start(model, amiga.disk("screen.adf", StandardScreenDisk.adf(tv)), showBorder = true)
        // The disk's screen, not Kickstart's white one before it: a black border round white.
        val whole = eventually(timeoutMs = 30_000) { frame()?.takeIf { !white(it.pixels().first()) && it.pixels().any(::white) } }
        assertEquals("BORDER on: PUAE's whole $tv frame", tv.frame.width to tv.frame.height, whole[0] to whole[1])
        val screen = tv.standardScreen
        assertEquals("the $tv standard screen in it", screen.width * screen.height, whole.pixels().count(::white))
        val perSecond = amiga.framesIn(PACE_MS) * 1000.0 / PACE_MS
        assertTrue("$perSecond frames a second: not a $tv Amiga's ${amiga.fps}", perSecond in amiga.fps * 0.9..amiga.fps * 1.1)
        val before = counter()

        // Under VIEW's menu the machine is paused: one frame is drawn so the change shows.
        amiga.process.setPaused(true)
        val pausedAt = PcHost.framesRun()
        assertTrue(amiga.process.setOptions(machine.border.options(false)))
        assertTrue(amiga.process.setOptions(machine.fastLoading.options(true)))
        amiga.process.drawWhilePaused()
        val cropped = eventually(timeoutMs = 10_000) { frame()?.takeIf { it[0] == screen.width && it[1] == screen.height } }
        assertEquals("one frame drawn while paused, no more", 1L, PcHost.framesRun() - pausedAt)
        amiga.process.setPaused(false)
        assertEquals("BORDER off: the game's window, every pixel the screen's", screen.width * screen.height, cropped.pixels().count(::white))
        assertEquals("the picture area: the standard screen", screen, machine.border.hiddenScreen(model))

        assertTrue(amiga.process.setOptions(machine.border.options(true)))
        eventually(timeoutMs = 10_000) { frame()?.takeIf { it[0] == tv.frame.width && it[1] == tv.frame.height } }
        val after = counter()
        assertTrue("the Amiga ran on through the switches ($before, then $after): a reset clears its memory", after > before)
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
