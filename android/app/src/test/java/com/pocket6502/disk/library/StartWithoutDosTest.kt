package com.pocket6502.disk.library

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** START A PROGRAM without DOS (START_WITHOUT_DOS.md): which files, and their bytes. */
class StartWithoutDosTest {

    private val size = 35 * 16 * 256
    private fun at(t: Int, s: Int) = (t * 16 + s) * 256

    /** DOS 3.3's boot sector's first 48 bytes. */
    private val dosBoot = ("01A527C909D018A52B4A4A4A4A09C0853FA95C853E18ADFE086DFF088DFE08AE" +
        "FF083015BD4D08853DCEFF08ADFE0885").chunked(2).map { it.toInt(16).toByte() }

    /** Beautiful Boot's: differs from DOS's at byte 6. */
    private val loaderBoot = ("01A527C909D010A52B4A4A4A4A09C08D3008A9008D0CC0AE55083015BD4508" +
        "853DCE5508AD56088527CE5608A62B4C5C").chunked(2).map { it.toInt(16).toByte() }

    private class DiskFile(val name: String, val type: Int, val content: ByteArray)

    /** A DOS-order disk: [boot] at T0 S0, a catalog of [files], each file's sectors from track 3 on. */
    private fun disk(boot: List<Byte>, files: List<DiskFile>): ByteArray {
        val d = ByteArray(size)
        boot.forEachIndexed { i, b -> d[i] = b }
        val vtoc = at(17, 0)
        d[vtoc + 1] = 17; d[vtoc + 2] = 15; d[vtoc + 3] = 3; d[vtoc + 0x35] = 16
        var next = 3 * 16                       // next free sector, as track*16+sector
        fun take(): Int = next++
        files.forEachIndexed { i, f ->
            val list = take()
            val e = at(17, 15) + 0x0B + i * 35
            d[e] = (list / 16).toByte(); d[e + 1] = (list % 16).toByte(); d[e + 2] = f.type.toByte()
            for (k in 0 until 30) d[e + 3 + k] = ((f.name.getOrElse(k) { ' ' }.code) or 0x80).toByte()
            f.content.toList().chunked(256).forEachIndexed { p, chunk ->
                val ts = take()
                d[at(list / 16, list % 16) + 12 + p * 2] = (ts / 16).toByte()
                d[at(list / 16, list % 16) + 13 + p * 2] = (ts % 16).toByte()
                chunk.forEachIndexed { k, b -> d[ts * 256 + k] = b }
            }
        }
        return d
    }

    /** A binary file's bytes as DOS keeps them: address, length, then [body]. */
    private fun binary(address: Int, body: ByteArray, length: Int = body.size) =
        byteArrayOf(address.toByte(), (address shr 8).toByte(), length.toByte(), (length shr 8).toByte()) + body

    private val game = ByteArray(700) { (it * 7).toByte() }

    @Test
    fun aBinaryFileOnALoaderDiskIsReadWithItsHeader() {
        val d = disk(loaderBoot, listOf(DiskFile("README", 0x00, ByteArray(10)), DiskFile("GAME", 0x04, binary(0x0800, game))))
        val f = DiskDirectory.binaryToStartWithoutDos("x.dsk", d, "GAME")!!
        assertEquals(0x0800, f.address)
        assertArrayEquals(game, f.data)
        assertEquals(256, f.tsList.size)
        // the list is the file's own: its first data sector is listed first
        assertEquals(3, f.tsList[12].toInt())
    }

    @Test
    fun aDos33DiskGoesThroughDos() {
        val d = disk(dosBoot, listOf(DiskFile("GAME", 0x04, binary(0x0800, game))))
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.dsk", d, "GAME"))
    }

    @Test
    fun onlyBinaryFiles() {
        val d = disk(loaderBoot, listOf(DiskFile("HELLO", 0x02, binary(0x0801, game))))
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.dsk", d, "HELLO"))
    }

    @Test
    fun aFileNotOnTheDisk() {
        val d = disk(loaderBoot, listOf(DiskFile("GAME", 0x04, binary(0x0800, game))))
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.dsk", d, "OTHER"))
    }

    @Test
    fun headersThatDontFit() {
        // past $BFFF
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.dsk",
            disk(loaderBoot, listOf(DiskFile("A", 0x04, binary(0xBF00, game)))), "A"))
        // empty
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.dsk",
            disk(loaderBoot, listOf(DiskFile("A", 0x04, binary(0x0800, ByteArray(0))))), "A"))
        // longer than the file's sectors
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.dsk",
            disk(loaderBoot, listOf(DiskFile("A", 0x04, binary(0x0800, game, length = 5000)))), "A"))
    }

    @Test
    fun aShortHeaderLengthIsAllThatsLoaded() {
        // Beautiful Boot's 1 KB stubs: the header says $03FB, the sectors go on.
        val d = disk(loaderBoot, listOf(DiskFile("STUB", 0x04, binary(0x07FD, game, length = 0x0100))))
        val f = DiskDirectory.binaryToStartWithoutDos("x.dsk", d, "STUB")!!
        assertArrayEquals(game.copyOfRange(0, 0x100), f.data)
    }

    @Test
    fun aLockedFileStarts() {
        val d = disk(loaderBoot, listOf(DiskFile("GAME", 0x84, binary(0x0800, game))))
        assertNotNull(DiskDirectory.binaryToStartWithoutDos("x.dsk", d, "GAME"))
    }

    @Test
    fun notAFloppy() {
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.hdv", ByteArray(size), "GAME"))
        assertNull(DiskDirectory.binaryToStartWithoutDos("x.dsk", ByteArray(1000), "GAME"))
    }

    /**
     * Real disks, when there are some: POCKET6502_DISKS=DIR (e.g. Asimov's
     * file_based folder) writes, for every binary file on every disk, the
     * address and length it would start without DOS to build/without-dos.txt
     * (tools/harness/README.md compares it with the desktop harness).
     */
    @Test
    fun realDisks() {
        val dir = System.getenv("POCKET6502_DISKS")?.let { java.io.File(it) } ?: return
        val out = StringBuilder()
        dir.listFiles().orEmpty().sortedBy { it.name }.forEach { f ->
            val bytes = f.readBytes()
            DiskDirectory.entries(f.name, bytes).orEmpty().filter { it.type == 'B' }.forEach { e ->
                val b = DiskDirectory.binaryToStartWithoutDos(f.name, bytes, e.name)
                out.append(f.name).append('\t').append(e.name).append('\t')
                    .append(if (b == null) "-" else "%04X %04X".format(b.address, b.data.size)).append('\n')
            }
        }
        java.io.File("build/without-dos.txt").writeText(out.toString())
    }
}
