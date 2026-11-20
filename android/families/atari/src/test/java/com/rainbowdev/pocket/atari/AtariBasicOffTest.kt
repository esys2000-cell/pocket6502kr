package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * The 800XL started with nothing in it and its BASIC switched off, as
 * holding OPTION at power-on does: the OS switches BASIC out and says so
 * in BASICF. With no disk AltirraOS then draws its own boot picture (in
 * graphics, so not readable as text); Atari's OS would show its Self Test.
 */
@Category(PcHostTest::class)
class AtariBasicOffTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun withBasicOffTheOsSwitchesItOut() {
        atari.start(atari.write("nothing.m3u", ByteArray(0)), mapOf("atari800_internalbasic" to "disabled"))
        eventually(10_000) { atari.peek(BASICF).takeIf { it != 0 } }
    }

    private companion object {
        /** The XL OS's note of BASIC: 0 while it's in, not 0 once switched out. */
        const val BASICF = 0x3F8
    }
}
