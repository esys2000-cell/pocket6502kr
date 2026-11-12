package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.FastLoading
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * libretro-atari800 on the PC at the Atari's own speed: the tape
 * [AtariTapeBootTest] boots, about 16 s of the Atari's time, boots in far
 * less of ours, as the engine runs its first load flat out while the
 * core's tape light is on (patch 0002).
 */
@Category(PcHostTest::class)
class AtariTapeLoadsFastTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aTapeBootsFasterThanTheAtariWould() {
        val options = mapOf("atari800_cassboot" to "enabled", "atari800_sioaccel" to "disabled")
        val tape = atari.write("boot.cas", AtariPrograms.bootTape("BOOTED FROM TAPE"))
        atari.start(tape, options, speedPercent = OWN_SPEED, loadingLights = setOf(AtariOnPc.LED_TAPE), fastLoading = FastLoading.FIRST_LOAD)

        atari.awaitScreen("BOOTED FROM TAPE", timeoutMs = 5_000)
    }

    private companion object {
        const val OWN_SPEED = 100
    }
}
