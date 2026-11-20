package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.MediaResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A disk put in drive 1 during play, through the core's disk control, is
 * the one the Atari finds: a cold start (SHIFT and RESET on the core's
 * keyboard, as switching the Atari off and on) boots it. The core's own
 * reset (retro_reset) would put the first disk back instead.
 */
@Category(PcHostTest::class)
class AtariDiskSwapTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aDiskPutInDuringPlayBootsAtTheNextColdStart() {
        atari.start(atari.write("one.atr", AtariPrograms.bootDisk("DISK ONE")))
        atari.awaitScreen("DISK ONE")
        val two = atari.write("two.atr", AtariPrograms.bootDisk("DISK TWO"))
        assertEquals("the core takes the disk during play", MediaResult.Done, atari.process.insert(two.path))
        atari.process.key(RIGHT_SHIFT, down = true)
        atari.process.key(RESET, down = true)
        Thread.sleep(HOLD_MS)
        atari.process.key(RESET, down = false)
        atari.process.key(RIGHT_SHIFT, down = false)
        atari.awaitScreen("DISK TWO")
    }

    private companion object {
        const val RIGHT_SHIFT = 303 // RETROK_RSHIFT
        const val RESET = 286       // RETROK_F5: RESET, a cold start with SHIFT
        const val HOLD_MS = 200L
    }
}
