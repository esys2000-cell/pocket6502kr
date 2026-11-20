package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * START, SELECT and OPTION, the Atari's console keys, are F4, F3 and F2 on
 * the core's keyboard (platform.c): each reaches GTIA's CONSOL while it's
 * down, and lets go when it's up. A program of the test's own copies CONSOL
 * into RAM, where the test reads it.
 */
@Category(PcHostTest::class)
class AtariConsoleKeysTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun eachConsoleKeyReachesTheMachineWhileItsDown() {
        atari.start(atari.write("watch.xex", AtariPrograms.watcher("WATCHING")))
        atari.awaitScreen("WATCHING")
        awaitConsole(NONE_HELD)
        for ((key, bit) in listOf(F4 to START, F3 to SELECT, F2 to OPTION)) {
            atari.process.key(key, down = true)
            awaitConsole(NONE_HELD and bit.inv())
            atari.process.key(key, down = false)
            awaitConsole(NONE_HELD)
        }
    }

    private fun awaitConsole(expected: Int) {
        try {
            eventually(5_000) { (atari.peek(AtariPrograms.CONSOL_SEEN) and NONE_HELD).takeIf { it == expected } }
        } catch (late: IllegalStateException) {
            throw AssertionError("CONSOL never read %x, still %x".format(expected, atari.peek(AtariPrograms.CONSOL_SEEN) and NONE_HELD), late)
        }
    }

    private companion object {
        // RETROK_F2, F3, F4.
        const val F2 = 283
        const val F3 = 284
        const val F4 = 285
        // CONSOL's bits, 0 while the key is held.
        const val START = 1
        const val SELECT = 2
        const val OPTION = 4
        const val NONE_HELD = START or SELECT or OPTION
    }
}
