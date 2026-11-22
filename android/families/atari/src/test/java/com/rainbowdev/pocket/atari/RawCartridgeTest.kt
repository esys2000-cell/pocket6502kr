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
        assertTrue(problem, "it's 12 KB, which isn't a standard cartridge size" in problem)
    }

    @Test
    fun aSizeThatIsntWholeKilobytesIsGivenInBytes() {
        val problem = checkNotNull(rules.startProblem("Game.rom") { ByteArray(128 * 1024 + 16).inputStream() })
        assertTrue("128 KB would hide the 16 bytes over: $problem", "it's 131088 bytes" in problem)
    }

    @Test
    fun anImageLargerThanAnyCartridgeIsSaidToBeOverTheLargest() {
        val problem = checkNotNull(rules.startProblem("Game.rom") { ByteArray(2 * 1024 * 1024).inputStream() })
        assertTrue("the size is only read to just past the largest: $problem", "it's over 1024 KB" in problem)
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
