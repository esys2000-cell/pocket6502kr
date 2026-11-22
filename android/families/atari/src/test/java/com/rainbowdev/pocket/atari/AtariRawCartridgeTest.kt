package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A raw cartridge image (.rom) carries no type, and 16K fits several
 * (standard, OSS, MegaCart, Blizzard...). Where atari800 would ask, the
 * core guesses by size (carts_hash.c, get_800_cart_type_by_kb): a standard
 * 16K, which this one is. A size it has no guess for (12K) gets no
 * cartridge and a blank screen, so the family refuses those itself.
 */
@Category(PcHostTest::class)
class AtariRawCartridgeTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aRaw16kCartridgeIsTakenForAStandardOne() {
        atari.start(atari.write("game.rom", AtariPrograms.rawCartridge("RAW CARTRIDGE RUNS", kilobytes = 16)))
        atari.awaitScreen("RAW CARTRIDGE RUNS")
    }
}
