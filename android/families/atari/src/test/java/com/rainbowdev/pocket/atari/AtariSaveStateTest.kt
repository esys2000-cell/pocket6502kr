package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * A save state brings the Atari back to where it was saved: its memory
 * (the OS's frame clock, which counted on after the save) and its screen.
 */
@Category(PcHostTest::class)
class AtariSaveStateTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun loadingASaveStateBringsTheMachineBackToIt() {
        atari.start(atari.write("watch.xex", AtariPrograms.watcher("SAVED HERE")))
        atari.awaitScreen("SAVED HERE")
        val state = File(atari.write("state.bin", ByteArray(0)).path)

        atari.process.setPaused(true)
        val saved = clock()
        assertEquals(SaveStateResult.Done, atari.process.saveState(state.path))
        atari.process.setPaused(false)
        eventually(5_000) { clock().takeIf { it > saved + FRAMES_ON } }

        atari.process.setPaused(true)
        assertEquals(SaveStateResult.Done, atari.process.loadState(state.path))
        assertEquals("the frame clock is back where it was saved", saved, clock())
        atari.awaitScreen("SAVED HERE")
    }

    /** RTCLOK: the frames since power-on, high byte first. */
    private fun clock(): Int = (atari.peek(RTCLOK) shl 16) or (atari.peek(RTCLOK + 1) shl 8) or atari.peek(RTCLOK + 2)

    private companion object {
        const val RTCLOK = 0x12
        /** Long enough after the save to tell the clock moved on. */
        const val FRAMES_ON = 30
    }
}
