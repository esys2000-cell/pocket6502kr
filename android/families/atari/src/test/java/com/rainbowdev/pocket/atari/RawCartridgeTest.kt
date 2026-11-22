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
        assertEquals(RawCartridge.PROBLEM, problem("Game.rom", 12))
        assertEquals("16 bytes over 128 KB", RawCartridge.PROBLEM, rules.startProblem("Game.rom") { ByteArray(128 * 1024 + 16).inputStream() })
        assertEquals("an empty file", RawCartridge.PROBLEM, rules.startProblem("Game.rom") { ByteArray(0).inputStream() })
    }

    /** atari800 reads an image that starts with a .car header as one, whatever its name (AtariRomNamedCarStartsTest). */
    @Test
    fun aCarNamedRomStarts() {
        assertNull(rules.startProblem("Game.rom") { (CART + ByteArray(12 + 128 * 1024)).inputStream() })
    }

    @Test
    fun aCarNamesItsTypeWhateverItsSize() {
        assertNull(problem("Game.car", 12))
    }

    @Test
    fun anImageIsReadNoFurtherThanTheLargestCartridge() {
        var read = 0L
        val endless = object : java.io.InputStream() {
            override fun read(): Int = 0.also { read++ }
        }
        assertEquals(RawCartridge.PROBLEM, RawCartridge.problem(endless))
        assertTrue("read $read bytes of an endless file", read <= 1024L * 1024 + 1)
    }

    private companion object {
        val CART = "CART".toByteArray(Charsets.US_ASCII)
    }
}
