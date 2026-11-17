package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.FrameSize
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/** The engine's native code on the PC: the core's frames, whole or cropped, and its lights reach the test through their memory. */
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

        val snapshot = eventually { game.process.snapshotFrame(FrameCrop.NONE) }
        assertEquals(listOf(FakeCore.WIDTH, FakeCore.HEIGHT), snapshot.take(2))
        snapshot.drop(2).forEachIndexed { i, pixel -> assertEquals("pixel $i", i, FakeCore.place(pixel)) }
        val first = FakeCore.frameNumber(snapshot[2])
        eventually { game.process.snapshotFrame(FrameCrop.NONE)?.takeIf { FakeCore.frameNumber(it[2]) != first } }

        val crop = FrameCrop(left = 1, top = 2, right = 3, bottom = 1)
        val shown = crop.of(FrameSize(FakeCore.WIDTH, FakeCore.HEIGHT))
        val cropped = eventually { game.process.snapshotFrame(crop) }
        assertEquals(listOf(shown.width, shown.height), cropped.take(2))
        cropped.drop(2).forEachIndexed { i, pixel ->
            val place = (crop.top + i / shown.width) * FakeCore.WIDTH + crop.left + i % shown.width
            assertEquals("cropped pixel $i", place, FakeCore.place(pixel))
        }

        eventually { game.process.lights().takeIf { it == 1 shl FakeCore.DRIVE_LIGHT } }
        assertEquals(FakeCore.PIXEL_ASPECT, PcHost.pixelAspect(), 1e-9)
    }
}
