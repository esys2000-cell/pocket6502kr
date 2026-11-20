package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeKeyResult
import com.rainbowdev.pocket.core.TapeMotion
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: VICE's datasette as the TAPE light's deck (patch
 * 0007). The start presses PLAY and the tape loads; then the deck's keys
 * wind it as a real datasette's would, its counter following.
 */
@Category(PcHostTest::class)
class C64TapeDeckTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theDatasettesKeysWindTheTapeAndItsCounterFollows() {
        val tape = c64.write("tape.tap", TestMedia.tap(Program("FROM-TAPE", TestPrograms.program("FROM TAPE", Ending.Ready))))
        c64.start(mapOf(C64Slots.TAPE.id to tape))
        val deck = checkNotNull(c64.engine.capabilities.tapeDeck) { "the C64 has a tape deck" }
        assertEquals(C64Slots.TAPE.id, deck.slot)

        eventually { deck.now()?.takeIf { it.motion == TapeMotion.PLAYING } }
        c64.awaitScreen("FROM TAPE")
        val loaded = deck.now()!!.counter
        assertTrue("the counter moved as the tape played, to $loaded", loaded > 0)

        assertEquals(TapeKeyResult.Pressed, deck.press(TapeKey.REWIND))
        eventually { deck.now()?.takeIf { it == TapeDeckNow(TapeMotion.STOPPED, 0) } }

        assertEquals(TapeKeyResult.Pressed, deck.press(TapeKey.FORWARD))
        eventually { deck.now()?.takeIf { it.motion == TapeMotion.FORWARDING && it.counter > 0 } }
        assertEquals(TapeKeyResult.Pressed, deck.press(TapeKey.STOP))
        eventually { deck.now()?.takeIf { it.motion == TapeMotion.STOPPED } }

        assertEquals(TapeKeyResult.Pressed, deck.press(TapeKey.RESET_COUNTER))
        eventually { deck.now()?.takeIf { it.counter == 0 } }
    }
}
