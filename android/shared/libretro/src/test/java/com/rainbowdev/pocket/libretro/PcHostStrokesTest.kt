package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.libretro.FakeCoreOnPc.Companion.RETROK_A
import com.rainbowdev.pocket.libretro.FakeCoreOnPc.Companion.RETROK_LSHIFT
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/** The engine's native code on the PC: a key sent with a modifier reaches the core a frame after it, and goes before it. */
@Category(PcHostTest::class)
class PcHostStrokesTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun aStrokesModifierIsHeldAFrameEitherSideOfItsKey() {
        val shiftedA = KeyStroke(RETROK_A, RETROK_LSHIFT)
        assertEquals(LoadResult.Loaded, game.load())
        game.process.run()
        game.process.key(shiftedA.code, true)
        eventually { game.ram().takeIf { it.keys.size == 2 } }
        game.process.key(shiftedA.code, false)

        val ram = eventually { game.ram().takeIf { it.keys.size == 4 } }
        assertEquals(
            listOf(RETROK_LSHIFT to true, RETROK_A to true, RETROK_A to false, RETROK_LSHIFT to false),
            ram.keys
        )
        val (shiftDown, keyDown, keyUp, shiftUp) = ram.keyFrames
        assertEquals(shiftDown + 1, keyDown)
        assertEquals(keyUp + 1, shiftUp)
    }
}
