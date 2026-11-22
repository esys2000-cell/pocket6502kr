package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * libretro-atari800 on the PC boots a tape (.cas) of the test's own on the
 * 800XL, its first records' program running, with the options a tape game
 * needs:
 * - atari800_cassboot holds START at power-on. The core reads it after
 *   loading the tape, so its default (disabled) undoes the loader's hold.
 * - atari800_sioaccel off: with AltirraOS's 800XL the core's fast tape
 *   loading never reads the tape, and the boot fails. At the tape's own
 *   speed it boots.
 * The core lets go of START at the OS's beep and presses a key (patch 0001).
 */
@Category(PcHostTest::class)
class AtariTapeBootTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theTapesBootProgramRuns() {
        val options = mapOf("atari800_cassboot" to "enabled", "atari800_sioaccel" to "disabled")
        atari.start(atari.write("boot.cas", AtariPrograms.bootTape("BOOTED FROM TAPE")), options)
        atari.awaitScreen("BOOTED FROM TAPE")
    }
}
