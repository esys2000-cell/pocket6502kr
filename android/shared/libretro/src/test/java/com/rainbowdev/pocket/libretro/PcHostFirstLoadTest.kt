package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.FastLoading
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/**
 * The engine's native code on the PC, the first load fast: the game's
 * load from its start is, but once it has run 30 s of its own time with
 * no loading light on (runner.h's RUNNER_FIRST_LOAD_QUIET_S), a load at
 * last isn't. Its tray shut, the fake core's drive light is on.
 */
@Category(PcHostTest::class)
class PcHostFirstLoadTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun onlyTheFirstLoadRunsFlatOut() {
        val loading = LoadingPace(game)
        assertEquals(LoadResult.Loaded, game.load(loadingLights = setOf(FakeCore.DRIVE_LIGHT)))
        game.process.setFastLoading(FastLoading.FIRST_LOAD)
        game.process.run()
        loading.awaitLight(on = true)
        loading.assertFlatOut("during the first load")

        assertEquals(MediaResult.Done, game.process.eject())
        loading.awaitLight(on = false)
        game.process.setSpeedPercent(AS_FAST_AS_IT_GOES)
        val ended = game.ram().frames
        eventually { game.ram().frames.takeIf { it - ended > QUIET_FRAMES } }
        game.process.setSpeedPercent(OWN_SPEED)

        assertEquals(MediaResult.Done, game.process.insert(game.disk("three")))
        loading.awaitLight(on = true)
        loading.assertOwnPace("during a later load")
    }

    private companion object {
        const val AS_FAST_AS_IT_GOES = 100_000
        const val OWN_SPEED = 100
        /** RUNNER_FIRST_LOAD_QUIET_S at fake_core.h's FAKE_FPS, and a little more. */
        const val QUIET_FRAMES = 31 * 50
    }
}
