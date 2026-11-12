package com.rainbowdev.pocket.libretro

import org.junit.Assert.assertTrue

/** How fast [game]'s frames run at 100 %, against fake_core.h's FAKE_FPS, and its drive light. */
class LoadingPace(private val game: FakeCoreOnPc) {
    fun awaitLight(on: Boolean) {
        eventually { game.process.lights().takeIf { (it and DRIVE_LIGHT_BIT != 0) == on } }
    }

    fun assertFlatOut(during: String) {
        val frames = framesInASecond()
        assertTrue("$frames frames in a second $during", frames > 10 * FAKE_FPS)
    }

    fun assertOwnPace(during: String) {
        val frames = framesInASecond()
        assertTrue("$frames frames in a second $during", frames <= 2 * FAKE_FPS)
    }

    private fun framesInASecond(): Int {
        val first = game.ram().frames
        Thread.sleep(1000)
        return game.ram().frames - first
    }

    private companion object {
        /** fake_core.h's FAKE_FPS. */
        const val FAKE_FPS = 50
        const val DRIVE_LIGHT_BIT = 1 shl FakeCore.DRIVE_LIGHT
    }
}
