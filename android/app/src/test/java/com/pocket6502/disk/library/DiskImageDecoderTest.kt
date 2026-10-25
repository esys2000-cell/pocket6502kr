package com.pocket6502.disk.library

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DiskImageDecoderTest {

    private val size = 35 * 16 * 256

    /** The 64 6-and-2 disk bytes (Beneath Apple DOS, table 3.4). */
    private val diskBytes = intArrayOf(
        0x96, 0x97, 0x9A, 0x9B, 0x9D, 0x9E, 0x9F, 0xA6, 0xA7, 0xAB, 0xAC, 0xAD, 0xAE, 0xAF, 0xB2, 0xB3,
        0xB4, 0xB5, 0xB6, 0xB7, 0xB9, 0xBA, 0xBB, 0xBC, 0xBD, 0xBE, 0xBF, 0xCB, 0xCD, 0xCE, 0xCF, 0xD3,
        0xD6, 0xD7, 0xD9, 0xDA, 0xDB, 0xDC, 0xDD, 0xDE, 0xDF, 0xE5, 0xE6, 0xE7, 0xE9, 0xEA, 0xEB, 0xEC,
        0xED, 0xEE, 0xEF, 0xF2, 0xF3, 0xF4, 0xF5, 0xF6, 0xF7, 0xF9, 0xFA, 0xFB, 0xFC, 0xFD, 0xFE, 0xFF
    )

    /** DOS 3.3's interleave: physical sector → DOS logical sector. */
    private val logical = intArrayOf(0x0, 0x7, 0xE, 0x6, 0xD, 0x5, 0xC, 0x4, 0xB, 0x3, 0xA, 0x2, 0x9, 0x1, 0x8, 0xF)

    /** A DOS-order image whose every byte says where it is, so a misplaced byte shows. */
    private val dsk = ByteArray(size) { i -> ((i * 7) xor (i shr 8) xor (i shr 12)).toByte() }

    /**
     * 6-and-2 encoding of one sector, written from the layout (86 bytes of
     * low bit pairs, then 256 of high six bits, running exclusive-or, then
     * a checksum), not from the decoder. Real disks are checked separately.
     */
    private fun encode62(data: ByteArray): List<Int> {
        fun rev(b: Int) = ((b and 1) shl 1) or ((b and 2) shr 1)
        val d = IntArray(256) { data[it].toInt() and 0xFF }
        val six = IntArray(342)
        for (i in 0 until 86) {
            var v = rev(d[i]) or (rev(d[i + 86]) shl 2)
            if (i + 172 < 256) v = v or (rev(d[i + 172]) shl 4)
            six[i] = v
        }
        for (i in 0 until 256) six[86 + i] = d[i] shr 2
        val out = ArrayList<Int>(343)
        var prev = 0
        for (v in six) { out += diskBytes[v xor prev]; prev = v }
        out += diskBytes[prev]
        return out
    }

    private fun fourAndFour(v: Int) = listOf(((v shr 1) and 0x55) or 0xAA, (v and 0x55) or 0xAA)

    /** One track as a disk controller sees it, [trackSize] nibbles, starting [rotate] nibbles in. */
    private fun track(t: Int, trackSize: Int, rotate: Int = 0): IntArray {
        val n = ArrayList<Int>()
        repeat(48) { n += 0xFF }
        for (p in 0 until 16) {
            n += listOf(0xD5, 0xAA, 0x96) + fourAndFour(254) + fourAndFour(t) + fourAndFour(p) +
                fourAndFour(254 xor t xor p) + listOf(0xDE, 0xAA, 0xEB)
            repeat(6) { n += 0xFF }
            val o = (t * 16 + logical[p]) * 256
            n += listOf(0xD5, 0xAA, 0xAD) + encode62(dsk.copyOfRange(o, o + 256)) + listOf(0xDE, 0xAA, 0xEB)
            repeat(20) { n += 0xFF }
        }
        while (n.size < trackSize) n += 0xFF
        val a = n.take(trackSize).toIntArray()
        return IntArray(trackSize) { a[(it + rotate) % trackSize] }
    }

    private fun nib(trackSize: Int = 6656, rotate: Int = 0): ByteArray {
        val out = ByteArrayOutputStream()
        for (t in 0 until 35) track(t, trackSize, rotate).forEach { out.write(it) }
        return out.toByteArray()
    }

    private fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
    private fun le32(v: Int) = le16(v) + le16(v shr 16)
    private fun chunk(id: String, data: ByteArray) = id.toByteArray() + le32(data.size) + data

    private fun bits(nibbles: IntArray): ByteArray = ByteArray(nibbles.size) { nibbles[it].toByte() }

    private fun info() = ByteArray(60).also { it[0] = 2; it[1] = 1 }       // version, 5.25"
    private fun tmap() = ByteArray(160) { q -> if (q % 4 == 0 && q / 4 < 35) (q / 4).toByte() else 0xFF.toByte() }

    private fun woz2(rotate: Int = 0): ByteArray {
        val header = "WOZ2".toByteArray() + le32(0x0A0D0AFF) + le32(0)
        val tracks = (0 until 35).map { bits(track(it, 6400, rotate)) }
        val blocks = 13
        val entries = ByteArrayOutputStream()
        val data = ByteArrayOutputStream()
        tracks.forEachIndexed { i, b ->
            entries.write(le16(3 + i * blocks)); entries.write(le16(blocks)); entries.write(le32(b.size * 8))
            data.write(b.copyOf(blocks * 512))
        }
        repeat(160 - 35) { entries.write(ByteArray(8)) }
        val head = header + chunk("INFO", info()) + chunk("TMAP", tmap())
        // TRKS's track entries; the bits start at block 3 (byte 1536) of the file.
        val trksHeader = "TRKS".toByteArray() + le32(entries.size() + data.size())
        val pad = 1536 - head.size - trksHeader.size - entries.size()
        require(pad == 0) { "test WOZ layout: pad $pad" }
        return head + trksHeader + entries.toByteArray() + data.toByteArray()
    }

    private fun woz1(): ByteArray {
        val header = "WOZ1".toByteArray() + le32(0x0A0D0AFF) + le32(0)
        val trks = ByteArrayOutputStream()
        for (t in 0 until 35) {
            val b = bits(track(t, 6400))
            trks.write(b.copyOf(6646)); trks.write(le16(b.size)); trks.write(le16(b.size * 8)); trks.write(ByteArray(6))
        }
        return header + chunk("INFO", info().also { it[0] = 1 }) + chunk("TMAP", tmap()) + chunk("TRKS", trks.toByteArray())
    }

    private fun zip(name: String, data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> z.putNextEntry(ZipEntry("readme.txt")); z.write("hi".toByteArray()); z.putNextEntry(ZipEntry(name)); z.write(data) }
        return out.toByteArray()
    }

    private fun gz(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    private fun decoded(name: String, bytes: ByteArray) = DiskImageDecoder.unpack(name, bytes)?.second

    @Test
    fun nibDecodesToTheSameSectors() {
        assertArrayEquals(dsk, decoded("x.nib", nib()))
        assertArrayEquals("6384-nibble tracks", dsk, decoded("x.nib", nib(trackSize = 6384)))
        assertArrayEquals("a sector across the track's end", dsk, decoded("x.nib", nib(rotate = 3000)))
    }

    @Test
    fun wozDecodesToTheSameSectors() {
        assertArrayEquals(dsk, decoded("x.woz", woz2()))
        assertArrayEquals("track starts mid-sector", dsk, decoded("x.woz", woz2(rotate = 4321)))
        assertArrayEquals("WOZ1", dsk, decoded("x.woz", woz1()))
    }

    @Test
    fun zipAndGzUnpack() {
        assertArrayEquals(dsk, decoded("x.zip", zip("games/Game.dsk", dsk)))
        assertArrayEquals(dsk, decoded("x.dsk.gz", gz(dsk)))
        assertArrayEquals("a .nib in a zip", dsk, decoded("x.zip", zip("Game.nib", nib())))
        assertArrayEquals("a .woz in a .gz", dsk, decoded("x.woz.gz", gz(woz2())))
    }

    @Test
    fun aBadSectorIsLeftEmptyNotGarbage() {
        val n = nib()
        // Damage one data byte of track 0's first sector (physical 0 = DOS sector 0).
        val first = (0 until 6656).first { n[it] == 0xAD.toByte() && n[it - 1] == 0xAA.toByte() && n[it - 2] == 0xD5.toByte() }
        n[first + 50] = 0x96.toByte()
        val out = decoded("x.nib", n)!!
        assertArrayEquals(ByteArray(256), out.copyOfRange(0, 256))
        assertArrayEquals(dsk.copyOfRange(256, size), out.copyOfRange(256, size))
    }

    /** Memory: nothing over 1 MB is read, packed or not, so no hard disk and no zip bomb. */
    @Test
    fun bigFilesAreRefused() {
        val big = ByteArray(32 * 1024 * 1024)
        assertNull(decoded("hd.zip", zip("hd.po", big)))
        assertNull(decoded("hd.po.gz", gz(big)))
        assertNull(decoded("x.nib", ByteArray(DiskImageDecoder.MAX_BYTES + 1)))
        assertNull(DiskDirectory.files("hd.zip", zip("hd.hdv", ByteArray(100))))
    }

    @Test
    fun notADiskGivesNothing() {
        assertNull(decoded("x.nib", ByteArray(1000)))
        assertNull(decoded("x.woz", "WOZ2 not really".toByteArray()))
        assertNull(decoded("x.zip", zip("notes.txt", ByteArray(10))))
        assertNull(decoded("x.nib", ByteArray(35 * 6656)))          // all zeros: no sectors
    }
}
