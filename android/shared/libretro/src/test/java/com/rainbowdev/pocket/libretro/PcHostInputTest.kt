package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.libretro.FakeCoreOnPc.Companion.RETROK_A
import com.rainbowdev.pocket.libretro.FakeCoreOnPc.Companion.RETROK_LSHIFT
import com.rainbowdev.pocket.libretro.FakeCoreOnPc.Companion.RETROK_RETURN
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/** The engine's native code on the PC: keys, joypads, analog sticks, typing, options and a reset reach the core. */
@Category(PcHostTest::class)
class PcHostInputTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun whatTheAppSendsReachesTheCoreBetweenFrames() {
        assertEquals(LoadResult.Loaded, game.load(options = mapOf(FakeCore.OPTION to "green")))
        game.process.run()
        game.process.key(RETROK_RETURN, true)
        game.process.joypad(1, 0b1_0001)
        game.process.analog(1, LEFT_STICK, -32768, 12345)
        assertEquals(1, game.process.type(byteArrayOf('A'.code.toByte())))
        eventually { game.process.typingRemaining().takeIf { it == -1 } }
        game.process.reset()

        val ram = eventually { game.ram().takeIf { it.joypad(1) == 0b1_0001 && it.keys.size >= 5 && it.resets == 1 } }
        assertEquals("green", ram.option)
        assertEquals(-32768 to 12345, ram.analog(1, LEFT_STICK))
        assertTrue(ram.keys.contains(RETROK_RETURN to true))
        assertEquals(
            listOf(RETROK_LSHIFT to true, RETROK_A to true, RETROK_A to false, RETROK_LSHIFT to false),
            ram.keys.filter { it.first != RETROK_RETURN }
        )
    }

    private companion object {
        /** libretro.h's RETRO_DEVICE_INDEX_ANALOG_LEFT. */
        const val LEFT_STICK = 0
    }
}
