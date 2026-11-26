package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.coreFolders
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The frame [AtariMachine] starts the core with is the Atari's whole screen:
 * BASIC's 320×192 playfield sits inside it with the background colour all
 * round, so a game that draws more lines or wider than BASIC is never cut.
 */
@Category(PcHostTest::class)
class AtariScreenTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theFrameIsTheWholeScreenWithBasicsPlayfieldInside() {
        val machine = AtariMachine()
        val plan = machine.game(engineStart(model = AtariModel.XE_130, media = emptyMap()), atari.coreFolders()) as GamePlan.Ready
        atari.start(plan.game)
        atari.awaitScreen("Ready")
        val frame = eventually(10_000) { atari.frame() }
        val size = frame.size
        assertEquals("the Atari's whole screen", machine.frameSize(AtariModel.XE_130), size)
        val playfield = frame.at(size.width / 2, size.height / 2)
        val xs = mutableListOf<Int>()
        val ys = mutableListOf<Int>()
        for (y in 0 until size.height) for (x in 0 until size.width) {
            if (frame.at(x, y) == playfield) { xs += x; ys += y }
        }
        val around = FrameCrop(left = xs.min(), top = ys.min(), right = size.width - 1 - xs.max(), bottom = size.height - 1 - ys.max())
        assertEquals("320×192 in the middle, the background round it", FrameCrop(left = 8, top = 24, right = 8, bottom = 24), around)
    }
}
