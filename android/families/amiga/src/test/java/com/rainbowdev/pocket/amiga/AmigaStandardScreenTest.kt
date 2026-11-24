package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * VIEW → BORDER on the A500 ([AmigaMachine.border]): with the Amiga showing
 * its standard screen, white on a black border ([StandardScreenDisk]), PUAE's
 * frame is [AmigaMachine.FRAME] and the border off leaves the screen and
 * nothing else: every pixel white, and none of the screen's cut off.
 */
@Category(PcHostTest::class)
class AmigaStandardScreenTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun theBorderOffIsTheStandardScreenExactly() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        amiga.start(AmigaModel.A500, amiga.disk("screen.adf", StandardScreenDisk.adf()))
        val whole = eventually(timeoutMs = 30_000) {
            // The disk's screen, not Kickstart's white one before it: a black border round white.
            amiga.process.snapshotFrame(FrameCrop.NONE)?.takeIf { frame -> !white(frame.pixels().first()) && frame.pixels().any(::white) }
        }
        assertEquals("PUAE's frame", AmigaMachine.FRAME.width to AmigaMachine.FRAME.height, whole[0] to whole[1])
        val screen = checkNotNull(amiga.process.snapshotFrame(AmigaMachine.STANDARD_SCREEN))
        val size = AmigaMachine.STANDARD_SCREEN.of(AmigaMachine.FRAME)
        assertEquals("the border off: 640 × 512", size.width to size.height, screen[0] to screen[1])
        assertEquals("every pixel left is the screen's", size.width * size.height, screen.pixels().count(::white))
        assertEquals("all the screen is left: none of it was in the border", screen.pixels().count(::white), whole.pixels().count(::white))
    }

    /** A grab's pixels, after its width and height. */
    private fun IntArray.pixels(): List<Int> = drop(2)

    private fun white(argb: Int): Boolean = argb and 0xFFFFFF == 0xFFFFFF
}
