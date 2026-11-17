package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.SaveStateResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder
import java.io.File

/** The engine's native code on the PC: a state saved to a file loads back, and what goes wrong says so. */
@Category(PcHostTest::class)
class PcHostStatesTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun aStateSavedToAFileLoadsBack() {
        assertEquals(LoadResult.Loaded, game.load())
        game.process.run()
        game.process.reset()
        val saved = File(folders.root, "one.state")
        assertEquals(SaveStateResult.Done, game.process.saveState(saved.path))
        game.process.reset()
        assertEquals(2, game.ram().resets)

        assertEquals(SaveStateResult.Done, game.process.loadState(saved.path))
        assertEquals(1, game.ram().resets)
        assertEquals(SaveStateResult.NoFile, game.process.loadState(File(folders.root, "none.state").path))
        assertTrue(game.process.saveState("/proc/not-writable/x.state") is SaveStateResult.NotWritten)
    }
}
