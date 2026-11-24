package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * A game saving to an `.adf` on the A500 ([WritingDisk]): PUAE writes the
 * sector into the disk file it was given, the app's working copy, while it
 * runs, so the app's write-back (DiskSlotManager) finds it there without
 * the core being closed first.
 */
@Category(PcHostTest::class)
class AmigaDiskWriteTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun aSaveReachesTheDiskFileWhileTheAmigaRuns() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        val disk = amiga.disk("save.adf", WritingDisk.adf())
        amiga.start(AmigaModel.A500, disk)
        eventually(timeoutMs = 30_000) { amiga.long(WritingDisk.DONE_AT)?.takeIf { it == WritingDisk.DONE } }

        assertEquals("trackdisk's errors for the write and the flush", 0, amiga.word(WritingDisk.WRITE_ERROR))
        val offset = WritingDisk.SECTOR * WritingDisk.SECTOR_BYTES
        assertArrayEquals(
            "sector ${WritingDisk.SECTOR} in the file, the core still running", WritingDisk.PATTERN,
            disk.readBytes().copyOfRange(offset, offset + WritingDisk.SECTOR_BYTES)
        )
    }
}
