package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.SaveStateResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The engine's native code on the PC: a state loaded as a game starts (a
 * save's, before the first frame) isn't undone by the core finishing that
 * start in its first frame, as vice-libretro does.
 */
@Category(PcHostTest::class)
class PcHostEarlyStateTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun aStateLoadedBeforeTheFirstFrameStays() {
        assertEquals(LoadResult.Loaded, game.load())
        val state = File(folders.root, "later.state")
        assertEquals(SaveStateResult.Done, game.process.saveState(state.path))
        val bytes = state.readBytes()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, 1000)
        state.writeBytes(bytes)

        assertEquals(SaveStateResult.Done, game.process.loadState(state.path))
        game.process.run()
        eventually { game.ram().frames.takeIf { it > 1000 } }
    }
}
