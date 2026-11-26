package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A WHDLoad game starts as the app starts it (WHDLOAD_DESIGN.md): on the
 * A1200, from its archive in HD, with WHDLoad and the Kickstart tables
 * from the player's packages and no AmigaOS file. The game is Pacman 500
 * (jotd666, free): disks/amiga/Pacman.lha, made from its GitHub files; it
 * runs when its maze's blue fills the screen. Skips without the player's
 * Kickstart 3.1, the two packages (roms/amiga) and the game.
 */
@Category(PcHostTest::class)
class AmigaWhdloadGameTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun aWhdloadGameStartsOnTheA1200FromItsArchive() {
        amiga.kickstart("kick31.rom", AmigaModel.A1200)
        listOf(AmigaRoms.KICKSTART_31_A1200, AmigaRoms.WHDLOAD, AmigaRoms.KICKSTART_TABLES).forEach { amiga.rom(it.canonicalName) }
        val plan = amiga.startAsTheApp(AmigaModel.A1200, mapOf(AmigaSlots.HD.id to amiga.disk("Pacman.lha")))
        assertTrue("it starts: $plan", plan is GamePlan.Ready)
        eventually(timeoutMs = 60_000) {
            amiga.frame()?.let { frame -> frame.drop(2).count { it and 0xFFFFFF == MAZE_BLUE } }?.takeIf { it > MAZE_PIXELS }
        }
    }

    private companion object {
        /** Pacman 500's maze walls. */
        const val MAZE_BLUE = 0x2222FF
        /** Its maze has some 19,000 such pixels in PUAE's whole frame; no Kickstart screen has any. */
        const val MAZE_PIXELS = 10_000
    }
}
