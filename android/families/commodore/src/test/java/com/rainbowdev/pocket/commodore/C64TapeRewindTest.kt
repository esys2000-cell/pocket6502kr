package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeMotion
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: a tape of two programs played as a multi-load
 * game wants it. The start loads the first; LOAD finds the next one on,
 * PLAY still down; rewound to its start, LOAD asks for PLAY and finds the
 * first again.
 */
@Category(PcHostTest::class)
class C64TapeRewindTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aRewoundTapeLoadsItsFirstProgramAgain() {
        val tape = c64.write(
            "two.tap",
            TestMedia.tap(
                Program("PART1", TestPrograms.program("PART ONE", Ending.Ready)),
                Program("PART2", TestPrograms.program("PART TWO", Ending.Ready))
            )
        )
        c64.start(mapOf(C64Slots.TAPE.id to tape), fastLoading = true)
        val deck = checkNotNull(c64.engine.capabilities.tapeDeck)
        c64.awaitScreen("PART ONE")

        loadAndRun()
        c64.awaitScreen("PART TWO")

        deck.press(TapeKey.REWIND)
        eventually(30_000) { deck.now()?.takeIf { it.motion == TapeMotion.STOPPED && it.counter == 0 } }
        loadAndRun()
        c64.awaitScreen("PART ONE")
    }

    /**
     * LOAD, then RUN once it's loaded. PLAY stays down after a load, as on a
     * real datasette, so the C64 asks for it only when the deck is stopped
     * (after REWIND): then PLAY is pressed on the deck.
     */
    private fun loadAndRun() {
        c64.type("LOAD\n")
        val asked = eventually(30_000) {
            c64.screen().let { screen -> listOf(PRESS_PLAY, "SEARCHING").firstOrNull { it in screen.substringAfterLast("LOAD\n") } }
        }
        if (asked == PRESS_PLAY) c64.engine.capabilities.tapeDeck!!.press(TapeKey.PLAY)
        c64.awaitRows("LOADING", "READY.", timeoutMs = 90_000)
        c64.type("RUN\n")
    }

    private companion object {
        const val PRESS_PLAY = "PRESS PLAY ON TAPE"
    }
}
