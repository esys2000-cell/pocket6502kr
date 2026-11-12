package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * libretro-atari800 on the PC with no ROM files: AltirraOS, built into the
 * core, boots and runs a program, its screen editor printing a line.
 */
@Category(PcHostTest::class)
class AltirraBootTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aProgramPrintsWithAltirraOs() {
        atari.start(atari.write("hello.xex", AtariPrograms.printing("HELLO FROM POCKET")))
        atari.awaitScreen("HELLO FROM POCKET")
    }
}
