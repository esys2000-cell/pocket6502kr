package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * A save state of a disk game on libretro-atari800 on the PC keeps D1's disk
 * in even when the file the state names can't be read (patch 0014; see
 * AtariStateKeepsTheCartridgeTest): loaded, then reset (SYS → RESET, which
 * keeps D1's disk, patch 0004), the disk boots again.
 */
@Category(PcHostTest::class)
class AtariStateKeepsTheDiskTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aResetAfterLoadingAStateBootsTheDiskAgain() {
        val disk = atari.write("boot.atr", AtariPrograms.bootDisk(LINE))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.D1.id to disk.path))
        atari.awaitScreen(LINE)
        eventually { Unit.takeIf { atari.peek(RTCLOK_MIDDLE) > 0 } }

        val state = File(atari.newFolder(), "s.state")
        assertEquals(SaveStateResult.Done, atari.process.saveState(state.path))
        AtariStates.renameFile(state, "boot.atr", "gone.atr")
        assertEquals(SaveStateResult.Done, atari.process.loadState(state.path))

        atari.process.reset()
        try {
            eventually(60_000) {
                Unit.takeIf { atari.peek(RTCLOK_MIDDLE) == 0 && atari.peek(RTCLOK_LOW) >= SETTLED && LINE in atari.screen().orEmpty() }
            }
        } catch (late: IllegalStateException) {
            throw AssertionError("D1's disk didn't boot again after loading the state and resetting:\n${atari.screen()}", late)
        }
    }

    private companion object {
        const val LINE = "DISK KEPT BY THE STATE"
        const val RTCLOK_MIDDLE = 0x13
        const val RTCLOK_LOW = 0x14
        const val SETTLED = 100
    }
}
