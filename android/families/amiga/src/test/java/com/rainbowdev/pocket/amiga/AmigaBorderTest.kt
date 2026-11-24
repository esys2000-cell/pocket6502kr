package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * VIEW → BORDER on the A500 ([AmigaMachine.border]), with the Amiga showing
 * its standard screen, white on a black border ([StandardScreenDisk]): on,
 * PUAE's whole frame, the screen in it; switched off during play, PUAE's
 * crop leaves the standard screen and nothing else. PUAE takes the switch,
 * and FAST LOADING's, during play: the Amiga runs on, never reset.
 */
@Category(PcHostTest::class)
class AmigaBorderTest {
    @get:Rule val amiga = AmigaOnPc()
    private val machine = AmigaMachine()

    @Test
    fun theBorderOffIsTheGamesWindowAndTheAmigaRunsOnThroughTheSwitch() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        amiga.start(AmigaModel.A500, amiga.disk("screen.adf", StandardScreenDisk.adf()), showBorder = true)
        // The disk's screen, not Kickstart's white one before it: a black border round white.
        val whole = eventually(timeoutMs = 30_000) { frame()?.takeIf { !white(it.pixels().first()) && it.pixels().any(::white) } }
        assertEquals("BORDER on: PUAE's whole frame", AmigaMachine.FRAME.width to AmigaMachine.FRAME.height, whole[0] to whole[1])
        val screen = AmigaMachine.STANDARD_SCREEN
        assertEquals("the standard screen in it", screen.width * screen.height, whole.pixels().count(::white))
        val before = counter()

        assertTrue(amiga.process.setOptions(machine.border.options(false)))
        assertTrue(amiga.process.setOptions(machine.fastLoading.options(true)))
        val cropped = eventually(timeoutMs = 10_000) { frame()?.takeIf { it[0] == screen.width && it[1] == screen.height } }
        assertEquals("BORDER off: the game's window, every pixel the screen's", screen.width * screen.height, cropped.pixels().count(::white))

        assertTrue(amiga.process.setOptions(machine.border.options(true)))
        eventually(timeoutMs = 10_000) { frame()?.takeIf { it[0] == AmigaMachine.FRAME.width } }
        val after = counter()
        assertTrue("the Amiga ran on through the switches ($before, then $after): a reset clears its memory", after > before)
    }

    private fun frame(): IntArray? = amiga.process.snapshotFrame(FrameCrop.NONE)

    private fun counter(): Long = checkNotNull(amiga.long(StandardScreenDisk.COUNTER_AT)) { "the disk's counter" }

    /** A grab's pixels, after its width and height. */
    private fun IntArray.pixels(): List<Int> = drop(2)

    private fun white(argb: Int): Boolean = argb and 0xFFFFFF == 0xFFFFFF
}
