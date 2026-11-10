package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.SaveStateResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder
import java.io.File

/** The engine's native code on the PC: media goes in and out with its light, and a closed game is gone. */
@Category(PcHostTest::class)
class PcHostMediaTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun mediaGoesInAndOutAndAClosedGameIsGoneForGood() {
        assertEquals(LoadResult.Loaded, game.load())
        game.process.run()
        eventually { game.process.lights().takeIf { it == 1 shl FakeCore.DRIVE_LIGHT } }
        val disk = File(folders.root, "two.d64").apply { writeText("a disk") }

        assertEquals(MediaResult.Done, game.process.insert(disk.path))
        assertTrue(game.process.insert(File(folders.root, "missing.d64").path) is MediaResult.Refused)
        assertEquals(MediaResult.Done, game.process.eject())
        eventually { game.process.lights().takeIf { it == 0 } }

        game.process.close()
        assertTrue(game.process.gone)
        assertTrue(game.toldGone)
        assertEquals(MediaResult.Gone, game.process.insert(disk.path))
        assertEquals(SaveStateResult.NotRunning, game.process.saveState(File(folders.root, "after.state").path))
        val second = assertThrows(IllegalStateException::class.java) { PcProcessLauncher().launch {} }
        assertTrue(second.message!!.startsWith("one game a JVM"))
    }
}
