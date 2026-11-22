package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeMotion
import com.rainbowdev.pocket.libretro.MediaResult
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [AtariMachine] on the PC with a tape: the recorder's keys and counter
 * (patch 0009). The start presses PLAY and the tape boots, the counter
 * following it. The OS leaves the motor on for the booted program to read
 * on, so REWIND winds the tape back to where the counter began.
 */
@Category(PcHostTest::class)
class AtariTapeDeckTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theStartPlaysTheTapeAndRewindWindsItBack() {
        val tape = atari.write("boot.cas", AtariPrograms.bootTape("BOOTED FROM TAPE"))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.TAPE.id to tape.path))
        eventually { atari.process.tapeDeck()?.takeIf { it.motion == TapeMotion.PLAYING } }

        atari.awaitScreen("BOOTED FROM TAPE")
        val booted = atari.process.tapeDeck()!!.counter
        assertTrue("the counter turned as the tape played, to $booted", booted > 0)

        assertEquals(MediaResult.Done, atari.process.pressTapeKey(TapeKey.REWIND))
        eventually { atari.process.tapeDeck()?.takeIf { it == TapeDeckNow(TapeMotion.REWINDING, 0) } }
        assertEquals(MediaResult.Done, atari.process.pressTapeKey(TapeKey.STOP))
        assertEquals(TapeDeckNow(TapeMotion.STOPPED, 0), atari.process.tapeDeck())
    }
}
