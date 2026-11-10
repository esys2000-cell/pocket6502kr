package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.D64Directory.Entry
import com.rainbowdev.pocket.commodore.D64Directory.Type
import com.rainbowdev.pocket.commodore.TestMedia.Program
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** [D64Directory] against `.d64`s made here ([TestMedia]). */
class D64DirectoryTest {
    private val prg = byteArrayOf(0x01, 0x08, 0, 0)

    private fun file(name: String, type: Int = TestMedia.CLOSED_PRG) = Program(name, prg, type = type)

    @Test
    fun eachFileWithItsTypeInDirectoryOrderAndNoScratchedOnes() {
        val disk = TestMedia.d64("TYPES", "TY", listOf(
            file("GAME"), file("SCORES", type = 0x81), file("OLD", type = 0x00), file("HALF", type = 0x02),
            file("RULE", type = 0x80), file("DATA", type = 0x84), file("ODD", type = 0x87)
        ))
        assertEquals(listOf(
            Entry("GAME", Type.PRG, closed = true),
            Entry("SCORES", Type.SEQ, closed = true),
            Entry("HALF", Type.PRG, closed = false),
            Entry("RULE", Type.DEL, closed = true),
            Entry("DATA", Type.REL, closed = true),
            Entry("ODD", null, closed = true)
        ), D64Directory.entries(disk))
    }

    @Test
    fun aNameIsWhatListShowsAsCharactersWithAnythingElseAsAQuestionMark() {
        val bytes = byteArrayOf(0x41, 0x31, 0x20, 0x5C, 0x5E, 0x5F, 0xC1.toByte(), 0x05, 0x3F, 0x2A)
        val sixteen = ByteArray(16) { (0x41 + it).toByte() }
        val disk = TestMedia.d64("NAMES", "NA", listOf(Program("", prg, bytes), Program("", prg, sixteen)))
        assertEquals(listOf("A1 £↑←??" + "?*", "ABCDEFGHIJKLMNOP"), D64Directory.entries(disk)!!.map { it.name })
    }

    @Test
    fun theDirectoryFollowsItsChainAcrossSectors() {
        val names = (1..20).map { "FILE $it" }
        val disk = TestMedia.d64("MANY", "MA", names.map(::file))
        assertEquals(names, D64Directory.entries(disk)!!.map { it.name })
    }

    @Test
    fun fortyTracksAndErrorBytesAreRead() {
        val disk = TestMedia.d64("SIZES", "SZ", listOf(file("GAME")))
        for (size in D64Directory.SIZES) {
            assertEquals("$size bytes", listOf("GAME"), D64Directory.entries(disk.copyOf(size))!!.map { it.name })
        }
    }

    @Test
    fun anotherSizeIsntADisk() {
        val disk = TestMedia.d64("SIZES", "SZ", listOf(file("GAME")))
        assertNull(D64Directory.entries(disk.copyOf(disk.size - 1)))
        assertNull(D64Directory.entries(disk.copyOf(D64Directory.MAX_BYTES + 1)))
    }

    @Test
    fun aChainThatLoopsOrLeavesTheDiskEndsTheDirectory() {
        val names = (1..12).map { "FILE $it" }
        val looped = TestMedia.d64("LOOP", "LP", names.map(::file))
        link(looped, track = 18, sector = 1)
        assertEquals(names, D64Directory.entries(looped)!!.map { it.name })

        val leaves = TestMedia.d64("LEAVE", "LV", names.map(::file))
        link(leaves, track = 36, sector = 0)  // a 35-track disk
        assertEquals(names, D64Directory.entries(leaves)!!.map { it.name })
    }

    /** The directory's second (here its last) sector, track 18 sector 4, links to [track] and [sector]. */
    private fun link(disk: ByteArray, track: Int, sector: Int) {
        val at = (17 * 21 + 4) * 256
        disk[at] = track.toByte()
        disk[at + 1] = sector.toByte()
    }
}
