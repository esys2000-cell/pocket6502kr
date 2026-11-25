package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: the drive pill shows where drive 8's head is
 * (VICE's patch 0008). Listing a disk reads its directory, which a 1541
 * keeps on track 18, so the head goes there.
 */
@Category(PcHostTest::class)
class C64DriveHeadTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun listingADiskTakesTheHeadToTrack18() {
        val disk = c64.write("game.d64", TestMedia.d64("DISK", "D1", listOf(Program("GAME", TestPrograms.program("GAME RUNS", Ending.Ready)))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to disk))
        c64.awaitScreen("GAME RUNS")
        c64.listDirectory()
        c64.awaitScreen("\"DISK")
        eventually(timeoutMs = 10_000) {
            c64.engine.capabilities.mediaActivity!!.snapshot()?.takeIf { it.active == C64Slots.DRIVE_8.id && it.track == DIRECTORY_TRACK }
        }
    }

    private companion object {
        /** Where a 1541 disk keeps its directory. */
        const val DIRECTORY_TRACK = 18
    }
}
