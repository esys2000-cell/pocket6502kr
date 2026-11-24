package com.rainbowdev.pocket.libretro

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/**
 * The engine's native code on the PC: a game whose core keeps its own time
 * ([FramePacing.CORE]) isn't also waited for by the host, so its frames run
 * back to back and the core's own waits set the pace. The fake core doesn't
 * wait, so back to back is many times its rate. And it isn't told it's
 * fast-forwarding for that: only a load is.
 */
@Category(PcHostTest::class)
class PcHostFramePacingTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun aCoreThatKeepsItsOwnTimeIsntAlsoWaitedFor() {
        assertEquals(LoadResult.Loaded, game.load(framePacing = FramePacing.CORE))
        game.process.run()
        eventually { game.ram().frames.takeIf { it > 0 } }
        val first = game.ram()
        Thread.sleep(1000)
        val then = game.ram()
        val frames = then.frames - first.frames
        assertTrue("$frames frames in a second: the host waited between them", frames > 10 * FakeCore.FPS)
        assertEquals("running back to back for the core's own pace isn't fast-forwarding",
            first.framesFastForwarded, then.framesFastForwarded)
    }
}
