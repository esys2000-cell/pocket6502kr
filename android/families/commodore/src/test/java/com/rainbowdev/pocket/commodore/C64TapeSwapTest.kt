package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeMotion
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: a cassette put in the datasette during play, as on
 * a real C64. The machine runs on, no key is pressed for it, and LOAD asks
 * for PLAY and loads from it; another put in after loads in its turn.
 */
@Category(PcHostTest::class)
class C64TapeSwapTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aTapePutInDuringPlayGoesIntoTheDeckAndLoads() {
        c64.start(fastLoading = true)
        c64.awaitScreen("READY.")
        val deck = checkNotNull(c64.engine.capabilities.tapeDeck)
        assertEquals("no tape yet", null, deck.now())

        insertAndLoad("SIDE A", deck)
        c64.awaitScreen("SIDE A")
        insertAndLoad("SIDE B", deck)
        c64.awaitScreen("SIDE B")
    }

    private fun insertAndLoad(title: String, deck: com.rainbowdev.pocket.core.TapeDeck) {
        val tape = c64.write("${title.replace(' ', '-')}.tap", TestMedia.tap(Program(title.replace(' ', '-'), TestPrograms.program(title, Ending.Ready))))
        assertEquals(0, c64.engine.insert(C64Slots.TAPE.id, tape.path))
        eventually { deck.now()?.takeIf { it == TapeDeckNow(TapeMotion.STOPPED, 0) } }
        c64.type("LOAD\n")
        c64.awaitScreen("PRESS PLAY ON TAPE")
        deck.press(TapeKey.PLAY)
        c64.awaitRows("LOADING", "READY.", timeoutMs = 90_000)
        c64.type("RUN\n")
    }
}
