package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * An Atari started with nothing in it is switched off and on by a reset,
 * still empty: its frame clock starts again and BASIC comes back to its
 * prompt (tools/patches/atari800-libretro/0004).
 */
@Category(PcHostTest::class)
class AtariResetBareTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun aBareAtariResetsToBasicAgain() {
        atari.start(atari.write("nothing.m3u", ByteArray(0)), mapOf("atari800_internalbasic" to "enabled"))
        atari.awaitScreen("Ready")
        val before = eventually(10_000) { clock().takeIf { it > RUNNING_FRAMES } }
        atari.process.reset()
        eventually(10_000) { clock().takeIf { it < before } }
        atari.awaitScreen("Ready")
    }

    /** RTCLOK: the frames since power-on, high byte first. */
    private fun clock(): Int = (atari.peek(RTCLOK) shl 16) or (atari.peek(RTCLOK + 1) shl 8) or atari.peek(RTCLOK + 2)

    private companion object {
        const val RTCLOK = 0x12
        /** Well past the start, so a restarted clock is plainly behind it. */
        const val RUNNING_FRAMES = 300
    }
}
