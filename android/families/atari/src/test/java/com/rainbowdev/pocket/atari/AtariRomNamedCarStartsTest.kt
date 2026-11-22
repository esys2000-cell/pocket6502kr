package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A `.car` file saved under a `.rom` name starts: atari800 reads an image
 * that isn't whole kilobytes by its `.car` header, whatever its name, so
 * [RawCartridge] lets it through rather than calling its size odd.
 */
@Category(PcHostTest::class)
class AtariRomNamedCarStartsTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aCarNamedRomStartsByItsHeader() {
        val rom = AtariPrograms.rawCartridge(LINE, kilobytes = 8)
        val image = carHeader(STANDARD_8K, rom) + rom
        atari.start(atari.write("game.rom", image))
        atari.awaitScreen(LINE)
    }

    /** "CART", the type and the checksum (the sum of the image's bytes), each big-endian, then four unused bytes. */
    private fun carHeader(type: Int, rom: ByteArray): ByteArray {
        val checksum = rom.sumOf { it.toInt() and 0xff }
        return "CART".toByteArray(Charsets.US_ASCII) + bigEndian(type) + bigEndian(checksum) + ByteArray(4)
    }

    private fun bigEndian(value: Int) = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())

    private companion object {
        const val LINE = "CAR NAMED ROM"
        /** atari800's CARTRIDGE_STD_8: the standard 8 KB cartridge. */
        const val STANDARD_8K = 1
    }
}
