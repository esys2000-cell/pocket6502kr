package com.rainbowdev.pocket.libretro

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/**
 * The engine's native code on the PC, fast loading on: while a loading
 * light is on, frames run back to back, and the core is told the frontend
 * is fast-forwarding; once it's off, at the core's own rate again, and not
 * told; with fast loading off, at that rate whatever the light. The fake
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
        game.process.setFastLoading(true)
        game.process.run()
        awaitLight(on = true)
        assertFlatOut("while loading")

        assertEquals(MediaResult.Done, game.process.eject())
        awaitLight(on = false)
        assertOwnPace("after the load")

        assertEquals(MediaResult.Done, game.process.insert(game.disk("three")))
        awaitLight(on = true)
        assertFlatOut("loading again")

        game.process.setFastLoading(false)
        assertOwnPace("loading with fast loading off")
    }

    private fun awaitLight(on: Boolean) {
        eventually { game.process.lights().takeIf { (it and DRIVE_LIGHT_BIT != 0) == on } }
    }

    private fun assertFlatOut(during: String) {
        val (frames, fastForwarded) = framesInASecond()
        assertTrue("$frames frames in a second $during", frames > 10 * FakeCore.FPS)
        assertTrue("told it was fast-forwarding on $fastForwarded of $frames frames $during", fastForwarded > 10 * FakeCore.FPS)
    }

    private fun assertOwnPace(during: String) {
        val (frames, fastForwarded) = framesInASecond()
        assertTrue("$frames frames in a second $during", frames <= 2 * FakeCore.FPS)
        assertTrue("told it was fast-forwarding on $fastForwarded frames $during", fastForwarded <= 1)
    }

    /** The frames run in a second, and those on which the core was told the frontend is fast-forwarding. */
    private fun framesInASecond(): Pair<Int, Int> {
        val first = game.ram()
        Thread.sleep(1000)
        val then = game.ram()
        return (then.frames - first.frames) to (then.framesFastForwarded - first.framesFastForwarded)
    }

    private companion object {
        const val DRIVE_LIGHT_BIT = 1 shl FakeCore.DRIVE_LIGHT
    }
}
