package com.rainbowdev.pocket.atari

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A raw cartridge image starts only at a size the core can type it by ([RawCartridge], [AtariLibrary]). */
class RawCartridgeTest {
    private val rules = AtariLibrary.rules

    private fun problem(name: String, kilobytes: Int) = rules.startProblem(name) { ByteArray(kilobytes * 1024).inputStream() }

    @Test
    fun aRawImageOfACartridgesSizeStarts() {
        listOf(8, 16, 32, 64, 128, 1024).forEach { assertNull("$it KB", problem("Game.rom", it)) }
    }

    @Test
    fun aRawImageOfNoCartridgesSizeIsRefusedSayingWhy() {
        val problem = checkNotNull(problem("Game.rom", 12))
        assertTrue(problem, "12 KB isn't a size Atari cartridges came in" in problem)
    }

    @Test
    fun aCarNamesItsTypeWhateverItsSize() {
        assertNull(problem("Game.car", 12))
    }

    @Test
    fun anImageIsReadNoFurtherThanTheLargestCartridge() {
        assertEquals(1024L * 1024 + 1, RawCartridge.size(ByteArray(4 * 1024 * 1024).inputStream()))
    }
}
