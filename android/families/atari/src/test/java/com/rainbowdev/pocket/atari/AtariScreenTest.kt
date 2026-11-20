package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * Where ANTIC's screen is in the core's whole frame, as [AtariMachine] starts
 * it: BASIC's blue playfield inside its black border. Hiding the border
 * (VIEW → BORDER) crops the frame to exactly the playfield.
 */
@Category(PcHostTest::class)
class AtariScreenTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun hidingTheBorderLeavesExactlyThePlayfield() {
        val machine = AtariMachine()
        val plan = machine.game(engineStart(model = AtariModel.XE_130, media = emptyMap()), atari.newFolder()) as GamePlan.Ready
        atari.start(plan.game)
        atari.awaitScreen("Ready")
        val frame = eventually(10_000) { atari.frame() }
        val size = frame.size
        assertEquals("the core's whole frame", machine.frameSize(AtariModel.XE_130), size)
        val playfield = frame.at(size.width / 2, size.height / 2)
        val xs = mutableListOf<Int>()
        val ys = mutableListOf<Int>()
        for (y in 0 until size.height) for (x in 0 until size.width) {
            if (frame.at(x, y) == playfield) { xs += x; ys += y }
        }
        val measured = FrameCrop(
            left = xs.min(), top = ys.min(), right = size.width - 1 - xs.max(), bottom = size.height - 1 - ys.max()
        )
        assertEquals(measured, machine.border.crop(AtariModel.XE_130))
    }
}
