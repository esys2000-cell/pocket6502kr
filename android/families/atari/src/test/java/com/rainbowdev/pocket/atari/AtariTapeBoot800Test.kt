package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * libretro-atari800 on the PC boots a tape (.cas) of the test's own on the
 * 400/800, whose AltirraOS reads the console keys once at power-on: the
 * core presses a key for the OS's beep only because it holds START for a
 * time, not for two reads (patch 0001). Its fast tape loading works here.
 */
@Category(PcHostTest::class)
class AtariTapeBoot800Test {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theTapesBootProgramRuns() {
        val options = mapOf("atari800_system" to "400/800 (OS B)", "atari800_cassboot" to "enabled")
        atari.start(atari.write("boot.cas", AtariPrograms.bootTape("BOOTED FROM TAPE")), options)
        atari.awaitScreen("BOOTED FROM TAPE")
    }
}
