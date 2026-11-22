package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * A save state of a cartridge game on libretro-atari800 on the PC keeps the
 * cartridge in, even when the file the state names can't be read: loaded,
 * then reset (SYS → RESET), the game starts again, as without the state
 * (AtariResetKeepsTheCartridgeTest). Found on the phone: Bruce X from a
 * save went to SELF TEST on a reset. The state had saved the cartridge's
 * path cut short (the engine process's working folder is "/" there, and
 * atari800 saved paths under it as relative, two characters off), so
 * loading it took the cartridge out and put none in (patch 0014).
 */
@Category(PcHostTest::class)
class AtariStateKeepsTheCartridgeTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aResetAfterLoadingAStateStartsTheCartridgeAgain() {
        atari.start(atari.write("game.car", AtariPrograms.cartridge(LINE)))
        atari.awaitScreen(LINE)
        eventually { Unit.takeIf { atari.peek(RTCLOK_MIDDLE) > 0 } }

        val state = File(atari.newFolder(), "game.state")
        assertEquals(SaveStateResult.Done, atari.process.saveState(state.path))
        // As on the phone: the state names a file that isn't there.
        AtariStates.renameFile(state, "game.car", "gone.car")
        assertEquals(SaveStateResult.Done, atari.process.loadState(state.path))

        atari.process.reset()
        try {
            eventually(60_000) {
                Unit.takeIf { atari.peek(RTCLOK_MIDDLE) == 0 && atari.peek(RTCLOK_LOW) >= SETTLED && LINE in atari.screen().orEmpty() }
            }
        } catch (late: IllegalStateException) {
            throw AssertionError("the cartridge didn't start again after loading the state and resetting:\n${atari.screen()}", late)
        }
    }

    private companion object {
        const val LINE = "CARTRIDGE KEPT BY THE STATE"
        const val RTCLOK_MIDDLE = 0x13
        const val RTCLOK_LOW = 0x14
        const val SETTLED = 100
    }
}
