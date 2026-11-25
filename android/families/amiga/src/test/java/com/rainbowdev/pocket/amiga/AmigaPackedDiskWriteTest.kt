package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/**
 * PUAE write-protects a packed disk itself (an `.adz`, a gzipped `.adf`, as
 * a `.dms` is packed), which [AmigaPackedDisks] relies on: a game saving to
 * one ([WritingDisk]) is told, when trackdisk writes the track (the flush;
 * the WRITE before only fills its buffer), 28, write-protected, as with the
 * tab open; and nothing is written anywhere: not the file, not a
 * `_save.adf` in the saves folder.
 */
@Category(PcHostTest::class)
class AmigaPackedDiskWriteTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun aPackedDiskIsWriteProtectedAndNothingIsWritten() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(WritingDisk.adf()) } }.toByteArray()
        val disk = amiga.disk("save.adz", packed)
        amiga.start(AmigaModel.A500, disk)
        eventually(timeoutMs = 30_000) { amiga.long(WritingDisk.DONE_AT)?.takeIf { it == WritingDisk.DONE } }

        val flushError = amiga.word(WritingDisk.WRITE_ERROR)?.and(0xFF)
        assertEquals("the Amiga is told on the flush: TDERR_WriteProt", WritingDisk.WRITE_PROTECTED, flushError)
        assertArrayEquals("the packed disk as it was", packed, disk.readBytes())
        assertEquals("no save image made", emptyList<String>(), amiga.saves.list()!!.toList())
    }
}
