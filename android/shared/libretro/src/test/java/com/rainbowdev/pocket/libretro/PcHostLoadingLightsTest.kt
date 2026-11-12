package com.rainbowdev.pocket.libretro

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/**
 * The engine's native code on the PC: while a loading light is on, frames
 * run back to back; once it's off, at the core's own rate again. The fake
 * core's drive light is on while its tray is shut.
 */
@Category(PcHostTest::class)
class PcHostLoadingLightsTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun framesRunBackToBackWhileALoadingLightIsOn() {
        assertEquals(LoadResult.Loaded, game.load(loadingLights = setOf(FakeCore.DRIVE_LIGHT)))
        game.process.run()
        eventually { game.process.lights().takeIf { it == 1 shl FakeCore.DRIVE_LIGHT } }

        val loading = framesInASecond()
        assertTrue("$loading frames in a second while loading", loading > 10 * FAKE_FPS)

        assertEquals(MediaResult.Done, game.process.eject())
        eventually { game.process.lights().takeIf { it == 0 } }
        val playing = framesInASecond()
        assertTrue("$playing frames in a second after", playing <= 2 * FAKE_FPS)
    }

    private fun framesInASecond(): Int {
        val first = game.ram().frames
        Thread.sleep(1000)
        return game.ram().frames - first
    }

    private companion object {
        /** fake_core.h's FAKE_FPS, the speed being 100%. */
        const val FAKE_FPS = 50
    }
}
