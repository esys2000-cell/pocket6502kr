package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * SAVES on a WHDLoad game: PUAE saves the running A1200, WHDLoad and its
 * mounted volumes with it, and a load brings the game back. Pacman 500, as
 * [AmigaWhdloadGameTest]; skips without the player's files.
 */
@Category(PcHostTest::class)
class AmigaWhdloadSaveStateTest {
    @get:Rule val amiga = AmigaOnPc()

    private fun mazeShows() = eventually(timeoutMs = 60_000) {
        amiga.frame()?.let { frame -> frame.drop(2).count { it and 0xFFFFFF == MAZE_BLUE } }?.takeIf { it > MAZE_PIXELS }
    }

    @Test
    fun aWhdloadGameSavedAndLoadedPlaysOn() {
        amiga.kickstart("kick31.rom", AmigaModel.A1200)
        listOf(AmigaRoms.KICKSTART_31_A1200, AmigaRoms.WHDLOAD, AmigaRoms.KICKSTART_TABLES).forEach { amiga.rom(it.canonicalName) }
        val plan = amiga.startAsTheApp(AmigaModel.A1200, mapOf(AmigaSlots.HD.id to amiga.disk("Pacman.lha")))
        assertTrue("it starts: $plan", plan is GamePlan.Ready)
        mazeShows()
        val state = File(amiga.saves, "pacman.state")
        assertEquals(SaveStateResult.Done, amiga.process.saveState(state.path))
        assertTrue("a state was written", state.length() > 0)
        assertEquals(SaveStateResult.Done, amiga.process.loadState(state.path))
        mazeShows()
    }

    private companion object {
        const val MAZE_BLUE = 0x2222FF
        const val MAZE_PIXELS = 10_000
    }
}
