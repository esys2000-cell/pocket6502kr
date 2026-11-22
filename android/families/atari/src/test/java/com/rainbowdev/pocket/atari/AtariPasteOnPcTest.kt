package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A paste on the real core: a BASIC line read by [AtariPaste] and typed
 * through the start's typing table, the line ended with RETURN; BASIC runs
 * it.
 */
@Category(PcHostTest::class)
class AtariPasteOnPcTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aPastedLineIsTypedAndRun() {
        atari.startBare(AtariModel.XE_130, roms = null)
        atari.awaitScreen("Ready")
        val paste = AtariPaste(capitals = true)
        val text = "print 6*7"
        val codes = text.indices.flatMap { (paste.read(text, it, switchOn = false) as PasteRead.Keys).codes } + paste.newline
        atari.process.type(codes.toByteArray())
        atari.awaitScreen("42")
    }
}
