package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * The core as we build it (our config.h, as on the phone) has VICE's
 * palettes built in, for VIEW → VIDEO, and none of Commodore's ROMs: those
 * are the user's own. Read against the user's ROMs (roms/c64): a piece of
 * each must be nowhere in the library.
 */
@Category(PcHostTest::class)
class C64CoreHasNoRomsTest {
    private val core = File(System.getProperty(PcC64.CORE_PROPERTY).orEmpty())

    private fun coreBytes(): ByteArray {
        assumeTrue("no PC build of vice-libretro at $core (tools/fetch-engines.sh)", core.isFile)
        return core.readBytes()
    }

    @Test
    fun noneOfTheC64sRomsIsBuiltIn() {
        val library = coreBytes()
        for (rom in C64Roms.catalog.specs) {
            val file = TestRoms.folder.resolve(rom.canonicalName)
            assumeTrue("no ${rom.canonicalName} in ${TestRoms.folder}", file.isFile)
            val bytes = file.readBytes()
            val piece = bytes.copyOfRange(bytes.size / 2, bytes.size / 2 + PIECE)
            assertEquals("${rom.canonicalName} is in the core", -1, library.indexOf(piece))
        }
    }

    @Test
    fun vicesPalettesAreBuiltIn() {
        val library = coreBytes()
        for (palette in C64Palette.entries - C64Palette.VICE) {
            val name = "${palette.coreValue(C64Model.C64)}.vpl".toByteArray()
            assertTrue("${palette.label}'s palette isn't built in", library.indexOf(name) >= 0)
        }
    }

    private fun ByteArray.indexOf(piece: ByteArray): Int =
        (0..size - piece.size).firstOrNull { at -> piece.indices.all { this[at + it] == piece[it] } } ?: -1

    private companion object {
        /** Long enough that no other bytes of the core would match it by chance. */
        const val PIECE = 64
    }
}
