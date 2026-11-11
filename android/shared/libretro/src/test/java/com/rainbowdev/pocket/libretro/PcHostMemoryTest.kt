package com.rainbowdev.pocket.libretro

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.rules.TemporaryFolder

/** The engine's native code on the PC: the core's memory is read by address space, and only where its map has some. */
@Category(PcHostTest::class)
class PcHostMemoryTest {
    @get:Rule val folders = TemporaryFolder()
    private val game by lazy { FakeCoreOnPc(folders.root) }

    @After
    fun closeTheGame() = game.process.close()

    @Test
    fun memoryIsReadByAddressSpaceWhereTheMapHasSome() {
        assertEquals(LoadResult.Loaded, game.load())
        game.process.run()
        assertArrayEquals(ByteArray(4) { FakeCore.ioByte(2 + it) }, game.process.readMemory("IO", FakeCore.IO_START + 2, 4))
        assertNull(game.process.readMemory("IO", FakeCore.IO_START + FakeCore.IO_SIZE - 2, 4))
        assertNull(game.process.readMemory("", FakeCore.IO_START, 1))
        game.process.close()
        assertNull(game.process.readMemory("IO", FakeCore.IO_START, 1))
    }
}
