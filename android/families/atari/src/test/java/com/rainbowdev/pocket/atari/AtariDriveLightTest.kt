package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * D1's busy light on libretro-atari800 on the PC (patch 0013): on while the
 * disk boots, at the Atari's own speed, and off once the program it booted
 * reads no more.
 */
@Category(PcHostTest::class)
class AtariDriveLightTest {
    @get:Rule val atari = AtariOnPc()

    private fun lit() = atari.process.lights() and (1 shl AtariOnPc.LED_DRIVE) != 0

    @Test
    fun theDriveLightIsOnWhileTheDiskBootsAndOffAfter() {
        val disk = atari.write("boot.atr", AtariPrograms.bootDisk("BOOTED FROM DISK"))
        atari.start(disk, mapOf("atari800_sioaccel" to "disabled"), speedPercent = OWN_SPEED)
        eventually(10_000) { Unit.takeIf { lit() } }
        atari.awaitScreen("BOOTED FROM DISK")
        eventually(10_000) { Unit.takeUnless { lit() } }
    }

    private companion object {
        const val OWN_SPEED = 100
    }
}
