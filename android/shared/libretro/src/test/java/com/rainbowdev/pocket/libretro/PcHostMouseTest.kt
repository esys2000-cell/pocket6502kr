package com.rainbowdev.pocket.libretro

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/** The engine's native code on the PC: the mouse, and options changed during play, reach the core. */
@Category(PcHostTest::class)
class PcHostMouseTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun theMouseAndAChangedOptionReachTheCoreDuringPlay() {
        assertEquals(LoadResult.Loaded, game.load(options = mapOf(FakeCore.OPTION to "green")))
        game.process.run()
        game.process.mouse(5, -3, LEFT)
        game.process.mouse(2, 1, LEFT or RIGHT)
        assertFalse(game.process.setOptions(mapOf(FakeCore.OPTION to "yellow", "no_such_option" to "on")))
        assertTrue(game.process.setOptions(mapOf(FakeCore.OPTION to "blue")))

        val ram = eventually { game.ram().takeIf { it.mouseMoved(0) == (7 to -2) && it.option == "blue" } }
        assertEquals(LEFT or RIGHT, ram.mouseButtons(0))
        assertEquals(0 to 0, ram.mouseMoved(1))
    }

    private companion object {
        const val LEFT = 1
        const val RIGHT = 2
    }
}
