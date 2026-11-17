package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** libretro-atari800 on the PC starts a cartridge (.car, its type in the header) of the test's own. */
@Category(PcHostTest::class)
class AtariCartridgeTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theCartridgeStarts() {
        atari.start(atari.write("hello.car", AtariPrograms.cartridge("STARTED FROM CARTRIDGE")))
        atari.awaitScreen("STARTED FROM CARTRIDGE")
    }
}
