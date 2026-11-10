package com.rainbowdev.pocket.libretro

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/** The engine's native code on the PC: the core's frames and lights reach the test through their memory. */
@Category(PcHostTest::class)
class PcHostFramesTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun theCoresPictureAndLightsAreReadFromTheFramesMemory() {
        assertEquals(LoadResult.Loaded, game.load())
        game.process.run()

        val snapshot = eventually { game.process.snapshotFrame() }
        assertEquals(listOf(FakeCore.WIDTH, FakeCore.HEIGHT), snapshot.take(2))
        snapshot.drop(2).forEachIndexed { i, pixel -> assertEquals("pixel $i", i, FakeCore.place(pixel)) }
        val first = FakeCore.frameNumber(snapshot[2])
        eventually { game.process.snapshotFrame()?.takeIf { FakeCore.frameNumber(it[2]) != first } }

        eventually { game.process.lights().takeIf { it == 1 shl FakeCore.DRIVE_LIGHT } }
    }
}
