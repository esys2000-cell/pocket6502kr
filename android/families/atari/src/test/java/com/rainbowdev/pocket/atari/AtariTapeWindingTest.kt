package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeMotion
import com.rainbowdev.pocket.libretro.MediaResult
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The recorder during play (patch 0009): a tape put in at BASIC's prompt
 * finds the keys up. BASIC has the motor off, so FORWARD doesn't wind it,
 * as on the 410; with the motor switched on from BASIC, as Atari's books
 * told players to, PLAY plays it and the keys wind it, the reel counter
 * following, below 000 too. The tape is read at its own speed, as a tape
 * game's start reads it ([AtariMachine]): the core's fast loading moves it
 * only as the OS reads it.
 */
@Category(PcHostTest::class)
class AtariTapeWindingTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun withTheMotorOnTheKeysPlayAndWindATapePutInDuringPlay() {
        atari.startBare(AtariModel.XE_130, roms = null, options = mapOf("atari800_sioaccel" to "disabled"))
        atari.awaitScreen("Ready")
        val process = atari.process
        assertNull("no tape in the recorder", process.tapeDeck())

        val tape = atari.write("boot.cas", AtariPrograms.bootTape("NEVER BOOTED"))
        assertEquals(MediaResult.Done, process.insertTape(tape.path))
        assertEquals("a tape goes in with the keys up", TapeDeckNow(TapeMotion.STOPPED, 0), process.tapeDeck())

        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.FORWARD))
        atari.awaitFrames(FRAMES)
        assertEquals("the motor's off, so the tape doesn't wind", TapeDeckNow(TapeMotion.FORWARDING, 0), process.tapeDeck())
        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.STOP))

        type("poke 54018,52")
        atari.awaitFrames(FRAMES)
        assertEquals("the motor runs, but no key is down", TapeDeckNow(TapeMotion.STOPPED, 0), process.tapeDeck())

        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.PLAY))
        eventually { process.tapeDeck()?.takeIf { it.motion == TapeMotion.PLAYING && it.counter > 0 } }

        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.FORWARD))
        val end = windsTo(TapeMotion.FORWARDING)
        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.REWIND))
        assertEquals("the tape's start is where the counter began", 0, windsTo(TapeMotion.REWINDING))

        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.FORWARD))
        assertEquals("the tape winds to the same end", end, windsTo(TapeMotion.FORWARDING))
        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.RESET_COUNTER))
        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.REWIND))
        // The reel turned a part turn past the end's digits: back from 000, the wheels show one less.
        val below = windsTo(TapeMotion.REWINDING)
        assertTrue("rewound past 000, the counter counts down from 999 as far as it counted up, to $below", below in 999 - end..1000 - end)

        assertEquals(MediaResult.Done, process.pressTapeKey(TapeKey.STOP))
        assertEquals(MediaResult.Done, process.ejectTape())
        assertNull("the tape is out", process.tapeDeck())
    }

    /** The counter once the tape stops moving, at an end, with the key still down. */
    private fun windsTo(motion: TapeMotion): Int {
        var last = -1
        return eventually {
            atari.awaitFrames(FRAMES)
            val deck = atari.process.tapeDeck()!!
            assertEquals(motion, deck.motion)
            deck.counter.takeIf { it == last }.also { last = deck.counter }
        }
    }

    private fun type(line: String) {
        val paste = AtariPaste(capitals = true)
        val codes = line.indices.flatMap { (paste.read(line, it, switchOn = false) as PasteRead.Keys).codes } + paste.newline
        atari.process.type(codes.toByteArray())
    }

    private companion object {
        /** A sixth of a second of the Atari's time: the motor runs that long before the tape's checked. */
        const val FRAMES = 10
    }
}
