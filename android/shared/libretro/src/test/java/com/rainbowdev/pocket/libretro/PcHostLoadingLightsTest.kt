package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.FastLoading
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/**
 * The engine's native code on the PC, every load fast: while a loading
 * light is on, frames run back to back; once it's off, at the core's own
 * rate again; with fast loading off, at that rate whatever the light. The
 * fake core's drive light is on while its tray is shut.
 */
@Category(PcHostTest::class)
class PcHostLoadingLightsTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun framesRunBackToBackWhileALoadingLightIsOn() {
        val loading = LoadingPace(game)
        assertEquals(LoadResult.Loaded, game.load(loadingLights = setOf(FakeCore.DRIVE_LIGHT)))
        game.process.setFastLoading(FastLoading.EVERY_LOAD)
        game.process.run()
        loading.awaitLight(on = true)
        loading.assertFlatOut("while loading")

        assertEquals(MediaResult.Done, game.process.eject())
        loading.awaitLight(on = false)
        loading.assertOwnPace("after the load")

        assertEquals(MediaResult.Done, game.process.insert(game.disk("three")))
        loading.awaitLight(on = true)
        loading.assertFlatOut("loading again")

        game.process.setFastLoading(FastLoading.OFF)
        loading.assertOwnPace("loading with fast loading off")
    }
}
