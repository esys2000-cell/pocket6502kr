package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The 800XL started with nothing in it and its BASIC switched on
 * (atari800_internalbasic): Altirra BASIC, built into the core, comes up
 * at its prompt, as BASIC does on an XL with no disk. Altirra's prompt is
 * "Ready", where Atari BASIC's is "READY". The empty list needs
 * tools/patches/atari800-libretro/0003: without it the core crashes.
 */
@Category(PcHostTest::class)
class AtariBasicOnTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun withBasicOnAndNothingInItComesUpReady() {
        atari.start(atari.write("nothing.m3u", ByteArray(0)), mapOf("atari800_internalbasic" to "enabled"))
        atari.awaitScreen("Altirra 8K BASIC")
        atari.awaitScreen("Ready")
    }
}
