package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The core's reset (SYS → RESET) switches the Atari off and on with its
 * cartridge still in, as the real machine does, so the game starts again:
 * tools/patches/atari800-libretro/0011. An 8K raw image fits several
 * cartridge types; the core chose one at the start, and reading the file
 * again would have to ask, so the reset left no cartridge (SELF TEST on
 * Atari's XL OS, AltirraOS's boot screen here).
 */
@Category(PcHostTest::class)
class AtariResetKeepsTheCartridgeTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aResetStartsTheRawCartridgeAgain() {
        atari.start(atari.write("game.rom", AtariPrograms.rawCartridge(LINE, kilobytes = 8)))
        atari.awaitScreen(LINE)
        eventually { Unit.takeIf { atari.peek(RTCLOK_MIDDLE) > 0 } }

        atari.process.reset()
        try {
            // The clock started again (a cold start), long enough ago for the OS to have cleared the screen.
            eventually(60_000) {
                Unit.takeIf { atari.peek(RTCLOK_MIDDLE) == 0 && atari.peek(RTCLOK_LOW) >= SETTLED && LINE in atari.screen().orEmpty() }
            }
        } catch (late: IllegalStateException) {
            throw AssertionError("the cartridge didn't start again after the reset:\n${atari.screen()}", late)
        }
    }

    private companion object {
        const val LINE = "CARTRIDGE STILL IN"
        /** RTCLOK's two low bytes, which a cold start sets to 0 and the OS counts up each frame. */
        const val RTCLOK_MIDDLE = 0x13
        const val RTCLOK_LOW = 0x14
        const val SETTLED = 60
    }
}
