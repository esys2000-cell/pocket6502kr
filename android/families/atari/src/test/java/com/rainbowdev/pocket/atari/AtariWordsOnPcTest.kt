package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * WORDS on the real core: BASIC's screen read as the app reads it, through
 * the memory map patch 0007 gives the host, and a word tapped where ANTIC
 * draws it.
 */
@Category(PcHostTest::class)
class AtariWordsOnPcTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun basicsPromptIsReadAndTapped() {
        atari.startBare(AtariModel.XE_130, roms = null)
        atari.awaitScreen("Ready")
        val text = eventually(10_000) { AtariTextScreen.read(atari.memory, ScreenArea.WHOLE)?.takeIf { "Ready" in it.line(1) } }
        assertEquals("Altirra 8K BASIC", text.line(0).trim().take(16))
        // Ready's first letters: columns 2 to 6 of row 1, under the OS's left margin.
        assertEquals("ready", text.wordAt((8 + 3.5f * 8) / 336, (24 + 1.5f * 8) / 240))
    }
}
