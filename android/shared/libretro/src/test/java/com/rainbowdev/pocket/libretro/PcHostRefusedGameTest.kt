package com.rainbowdev.pocket.libretro

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/** The engine's native code on the PC: a game the core refuses says so, with the core's reason. */
@Category(PcHostTest::class)
class PcHostRefusedGameTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun aGameTheCoreRefusesIsNotLoadedWithItsReason() {
        val result = game.load(lines = listOf("refuse"))
        assertTrue("not loaded: $result", result is LoadResult.NotLoaded)
        result as LoadResult.NotLoaded
        assertEquals(LoadProblem.REFUSED, result.problem)
        assertTrue("the core's reason: '${result.detail}'", result.detail.isNotBlank())
    }
}
