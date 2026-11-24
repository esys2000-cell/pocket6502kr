package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.amiga.AmigaOnPc.Companion.FPS
import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * FAST LOADING on the Amiga is PUAE's turbo floppy ([AmigaMachine.fastLoading]):
 * the whole disk ([ReadingDisk]) is read in well under the half minute a
 * turning drive needs at the least (measured: 406 frames with it, 2249
 * without; what's left is trackdisk's own waits for the motor and the head),
 * and the Amiga keeps its
 * own 50 frames a second meanwhile: the host doesn't run it flat out, so a
 * game that keeps its drive's motor on as it plays isn't sped up too.
 */
@Category(PcHostTest::class)
class AmigaFastLoadingTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun theDiskIsReadAtOnceAndTheAmigaKeepsItsSpeed() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        val started = System.nanoTime()
        amiga.start(AmigaModel.A500, amiga.disk("read.adf", ReadingDisk.adf()), fastLoading = true)
        val booted = eventually(timeoutMs = 30_000) { amiga.long(ReadingDisk.STARTED_AT)?.takeIf { it == ReadingDisk.STARTED }?.let { PcHost.framesRun() } }
        eventually(timeoutMs = 60_000) { amiga.long(WritingDisk.DONE_AT)?.takeIf { it == WritingDisk.DONE } }
        val frames = PcHost.framesRun()
        val seconds = (System.nanoTime() - started) / 1e9

        val reading = frames - booted
        assertTrue("$reading frames from the boot block's start to the whole disk read: a turning drive takes ${ReadingDisk.REAL_DRIVE_FRAMES}+", reading < ReadingDisk.REAL_DRIVE_FRAMES / 2)
        val perSecond = frames / seconds
        assertTrue("$perSecond frames a second: not the Amiga's own $FPS", perSecond < FPS * 1.2)
    }
}
