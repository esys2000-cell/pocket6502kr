package com.pocket6502.core

import com.pocket6502.core.IigsSystemDisk.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class IigsSystemDiskTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    /**
     * A ProDOS disk of [blocks] blocks whose top directory holds [files]
     * (and SYSTEM/START.GS.OS when [gsos]).
     */
    private fun prodos(blocks: Int, files: List<String>, gsos: Boolean = false): ByteArray {
        val d = ByteArray(blocks * 512)
        fun entry(block: Int, index: Int, type: Int, name: String, key: Int = 0) {
            val e = block * 512 + 4 + index * 39
            d[e] = ((type shl 4) or name.length).toByte()
            name.forEachIndexed { i, c -> d[e + 1 + i] = c.code.toByte() }
            d[e + 0x11] = (key and 0xFF).toByte(); d[e + 0x12] = (key shr 8).toByte()
        }
        // Block 2: the volume header (entry 0), then files.
        entry(2, 0, 0xF, "VOL")
        d[2 * 512 + 0x29] = (blocks and 0xFF).toByte(); d[2 * 512 + 0x2A] = (blocks shr 8).toByte()
        files.forEachIndexed { i, name -> entry(2, i + 1, 1, name) }
        if (gsos) {
            entry(2, files.size + 1, 0xD, "SYSTEM", key = 6)
            entry(6, 0, 0xE, "SYSTEM")
            entry(6, 1, 2, "START.GS.OS")
        }
        return d
    }

    private fun twoImg(data: ByteArray, format: Int = 1): ByteArray {
        val h = ByteArray(64)
        "2IMG".forEachIndexed { i, c -> h[i] = c.code.toByte() }
        fun put32(o: Int, v: Int) { for (i in 0..3) h[o + i] = (v shr (8 * i)).toByte() }
        put32(12, format); put32(20, data.size / 512); put32(24, 64); put32(28, data.size)
        return h + data
    }

    private fun kind(name: String, data: ByteArray): Kind {
        val file = File(temporaryFolder.root, name).apply { writeBytes(data) }
        return IigsSystemDisk.kindOf(file)
    }
    private fun needs(name: String, data: ByteArray) = kind(name, data) == Kind.NEEDS_SYSTEM_DISK
    private fun isSystem(name: String, data: ByteArray) = kind(name, data) == Kind.SYSTEM_DISK

    @Test
    fun a35InchDiskWithoutProdosNeedsTheSystemDisk() {
        assertTrue(needs("game.po", prodos(1600, listOf("GAME", "FINDER.DATA"))))
        assertTrue(needs("game.2mg", twoImg(prodos(1600, listOf("GAME")))))
    }

    @Test
    fun aDiskWithProdosStartsItself() {
        assertFalse(needs("game.po", prodos(1600, listOf("PRODOS", "GAME.SYSTEM"))))
        assertFalse(needs("game.2mg", twoImg(prodos(1600, listOf("PRODOS")))))
    }

    @Test
    fun floppiesAndOtherDisksAreLeftAlone() {
        // A 5.25" ProDOS data disk: slot 6, never moved.
        assertEquals(Kind.OTHER, kind("data.po", prodos(280, listOf("DATA"))))
        // Not ProDOS (DOS 3.3, or nothing at all), and formats this doesn't read.
        assertEquals(Kind.OTHER, kind("game.dsk", ByteArray(143_360)))
        assertEquals(Kind.OTHER, kind("big.po", ByteArray(819_200)))
        assertEquals(Kind.OTHER, kind("game.woz", prodos(1600, listOf("GAME"))))
        assertEquals(Kind.OTHER, kind("dos.2mg", twoImg(prodos(1600, listOf("GAME")), format = 0)))
        assertEquals(Kind.OTHER, kind("bad.2mg", ByteArray(100)))
        assertEquals(Kind.OTHER, IigsSystemDisk.kindOf(File(temporaryFolder.root, "gone.po")))
    }

    @Test
    fun aBrokenDirectoryIsLeftAlone() {
        val d = prodos(1600, listOf("GAME"))
        d[2 * 512 + 2] = 2      // block 2's "next block" is itself
        assertEquals(Kind.OTHER, kind("loop.po", d))
    }

    @Test
    fun theSystemDiskHasProdosAndStartGsos() {
        assertTrue(isSystem("sys.po", prodos(1600, listOf("PRODOS"), gsos = true)))
        assertFalse(isSystem("p8.po", prodos(1600, listOf("PRODOS"))))
        assertFalse(isSystem("noprodos.po", prodos(1600, listOf("X"), gsos = true)))
        assertFalse(isSystem("game.po", prodos(1600, listOf("GAME"))))
    }

    @Test
    fun packedDisksAreRead() {
        val zipped = temporaryFolder.newFile("sys.zip")
        ZipOutputStream(zipped.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("System.po")); z.write(prodos(1600, listOf("PRODOS"), gsos = true)); z.closeEntry()
        }
        assertEquals(Kind.SYSTEM_DISK, IigsSystemDisk.kindOf(zipped))
        val gz = temporaryFolder.newFile("1942.2mg.gz")
        GZIPOutputStream(gz.outputStream()).use { it.write(twoImg(prodos(1600, listOf("GAME")))) }
        assertEquals(Kind.NEEDS_SYSTEM_DISK, IigsSystemDisk.kindOf(gz))
        // A broken archive: treated as a disk that starts itself.
        assertEquals(Kind.OTHER, kind("broken.zip", byteArrayOf(1, 2, 3)))
    }

    /** A file the user picked: read through its open channel, which stays open for the caller. */
    @Test
    fun aChannelIsReadInPlace() {
        val zipped = temporaryFolder.newFile("sys.zip")
        ZipOutputStream(zipped.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("System.po")); z.write(prodos(1600, listOf("PRODOS"), gsos = true)); z.closeEntry()
        }
        RandomAccessFile(zipped, "r").channel.use { channel ->
            assertEquals(Kind.SYSTEM_DISK, IigsSystemDisk.kindOf("System.zip", channel))
            assertTrue(channel.isOpen)
        }
    }

    /** The real disks (gitignored `disks/`, see IIGS_DESIGN.md section 7), when they're there. */
    @Test
    fun realDisks() {
        val repo = generateSequence(File("").absoluteFile) { it.parentFile }.firstOrNull { File(it, "disks").isDirectory }
        val gsos = repo?.let { File(it, "disks/GSOS-System601.po") }
        val game = repo?.let { File(it, "disks/1942.2mg") }
        assumeTrue(gsos?.isFile == true)
        assertEquals(Kind.SYSTEM_DISK, IigsSystemDisk.kindOf(gsos!!))
        if (game?.isFile == true) assertEquals(Kind.NEEDS_SYSTEM_DISK, IigsSystemDisk.kindOf(game))
    }
}
